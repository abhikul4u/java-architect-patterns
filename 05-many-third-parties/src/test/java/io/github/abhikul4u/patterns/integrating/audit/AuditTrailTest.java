package io.github.abhikul4u.patterns.integrating.audit;

import io.github.abhikul4u.patterns.integrating.audit.AuditEntry.Stage;
import io.github.abhikul4u.patterns.integrating.tracking.ShipmentTracker;
import io.github.abhikul4u.patterns.integrating.translate.CourierATranslator;
import io.github.abhikul4u.patterns.integrating.translate.CourierBTranslator;
import io.github.abhikul4u.patterns.integrating.translate.Normalizer;
import io.github.abhikul4u.patterns.integrating.validate.EventValidator;
import io.github.abhikul4u.patterns.integrating.webhook.InboxProcessor;
import io.github.abhikul4u.patterns.integrating.webhook.WebhookReceiver;
import io.github.abhikul4u.patterns.integrating.webhook.WebhookVerifier;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Auditability: from any shipment status, back to the exact partner bytes, the mapping version
 * and the corrections behind it; and every rejected request on record.
 */
class AuditTrailTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T12:00:00Z"), ZoneOffset.UTC);
    private static final String SECRET = "whsec_current";
    private static final String JSON = "application/json";

    private final AuditTrail audit = new InMemoryAuditTrail();
    private final WebhookVerifier verifier = new WebhookVerifier(List.of(SECRET), Duration.ofMinutes(5), CLOCK);
    private final WebhookReceiver receiver = new WebhookReceiver(
            Map.of("courier-a", verifier, "courier-b", verifier), 1e9, 1e9, CLOCK, audit);
    private final InboxProcessor processor = new InboxProcessor(
            new Normalizer(List.of(new CourierATranslator(), new CourierBTranslator())),
            new EventValidator(CLOCK), new ShipmentTracker(), audit, CLOCK);

    private void send(String partner, String body) {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        receiver.receive(partner, JSON, WebhookVerifier.sign(SECRET, CLOCK.instant().getEpochSecond(), b), b);
    }

    private static String sha256(String body) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void aShipmentStatusTracesBackToTheExactBytesTheMappingAndTheCorrections() throws Exception {
        long seconds = Instant.parse("2026-12-29T09:35:00Z").getEpochSecond();   // Courier A's known defect
        String body = "{\"id\":\"A-7\",\"awb\":\"awb 1234 5678\",\"status_code\":\"7\",\"ts\":" + seconds + "}";
        send("courier-a", body);
        processor.drain(receiver);

        AuditEntry applied = audit.forEvent("courier-a", "A-7").getFirst();
        assertThat(applied.stage()).isEqualTo(Stage.APPLIED);
        assertThat(applied.mappingVersion()).isEqualTo("courier-a@2026-12-29");
        assertThat(applied.corrections()).containsExactly(
                "occurredAt: epoch seconds read as milliseconds", "trackingId: whitespace or letter case");

        // Same inbox id on both entries: received, then applied. The hash proves which bytes.
        List<AuditEntry> story = audit.forInbox(applied.inboxId());
        assertThat(story).extracting(AuditEntry::stage).containsExactly(Stage.RECEIVED, Stage.APPLIED);
        assertThat(story.getFirst().detail()).contains(sha256(body));
    }

    @Test
    void lateAndDuplicateEventsAreRecordedNotJustDropped() {
        String ofd = "{\"scan_id\":\"B-2\",\"waybill\":\"WB555\",\"scan_type\":\"OFD\",\"scan_time\":\"29-12-2026 09:05:00\"}";
        String itr = "{\"scan_id\":\"B-1\",\"waybill\":\"WB555\",\"scan_type\":\"ITR\",\"scan_time\":\"29-12-2026 07:30:00\"}";
        send("courier-b", ofd);
        send("courier-b", ofd);          // the partner retried
        send("courier-b", itr);          // and an older scan arrived last
        processor.drain(receiver);

        assertThat(audit.forEvent("courier-b", "B-2")).extracting(AuditEntry::stage)
                .containsExactly(Stage.APPLIED, Stage.DUPLICATE);
        assertThat(audit.forEvent("courier-b", "B-1")).extracting(AuditEntry::stage)
                .containsExactly(Stage.OLDER_THAN_CURRENT);
    }

    @Test
    void parkedMessagesAreRecordedWithTheReasonButNeverTheBody() {
        String secretish = "{\"scan_id\":\"B-9\",\"scan_type\":\"OFD\",\"scan_time\":\"29-12-2026 09:05:00\",\"customer_phone\":\"9876543210\"}";  // no waybill
        send("courier-b", secretish);
        send("courier-b", "<html>9876543210</html>");
        processor.drain(receiver);

        List<AuditEntry> parked = audit.entries().stream().filter(e -> e.stage() == Stage.PARKED).toList();
        assertThat(parked).hasSize(2);
        assertThat(parked.get(0).detail()).contains("waybill");
        assertThat(parked.get(1).detail()).startsWith("not valid JSON");
        assertThat(audit.entries()).noneMatch(e -> e.detail().contains("9876543210"));
    }

    @Test
    void everyRejectedRequestLeavesATraceWithoutItsContent() {
        byte[] body = "{\"scan_id\":\"B-3\"}".getBytes(StandardCharsets.UTF_8);
        receiver.receive("courier-b", JSON, WebhookVerifier.sign("guess", CLOCK.instant().getEpochSecond(), body), body);
        receiver.receive("courier-z", JSON, "t=1,v1=00", body);
        receiver.receive("courier-b", "text/plain", "t=1,v1=00", body);

        assertThat(audit.entries()).extracting(AuditEntry::stage).containsOnly(Stage.REJECTED);
        assertThat(audit.entries()).extracting(AuditEntry::detail)
                .anyMatch(d -> d.startsWith("401")).anyMatch(d -> d.startsWith("404")).anyMatch(d -> d.startsWith("415"))
                .noneMatch(d -> d.contains("B-3"));
    }

    @Test
    void everyTrackerOutcomeHasAnAuditStage() {
        assertThat(Arrays.stream(ShipmentTracker.Outcome.values()).map(Enum::name))
                .allMatch(name -> Arrays.stream(Stage.values()).anyMatch(s -> s.name().equals(name)));
    }

    @Test
    void theTrailCannotBeEditedThroughItsApi() {
        send("courier-b", "{\"scan_id\":\"B-4\",\"waybill\":\"WB556\",\"scan_type\":\"PKD\",\"scan_time\":\"29-12-2026 06:00:00\"}");
        List<AuditEntry> copy = audit.entries();
        assertThatThrownBy(copy::clear).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> copy.getFirst().corrections().add("x")).isInstanceOf(UnsupportedOperationException.class);
        assertThat(audit.entries()).hasSize(1);
    }
}
