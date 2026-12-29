package io.github.abhikul4u.patterns.integrating.webhook;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentStatus;
import io.github.abhikul4u.patterns.integrating.tracking.ShipmentTracker;
import io.github.abhikul4u.patterns.integrating.translate.CourierATranslator;
import io.github.abhikul4u.patterns.integrating.translate.CourierBTranslator;
import io.github.abhikul4u.patterns.integrating.translate.CourierCTranslator;
import io.github.abhikul4u.patterns.integrating.translate.Normalizer;
import io.github.abhikul4u.patterns.integrating.validate.EventValidator;
import io.github.abhikul4u.patterns.integrating.webhook.WebhookVerifier.Result;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookTest {

    private static final Instant NOW = Instant.parse("2026-12-29T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final String SECRET = "whsec_current";
    private static final String OLD_SECRET = "whsec_previous";
    private static final String JSON_TYPE = "application/json; charset=utf-8";
    private static final String BODY =
            "{\"scan_id\":\"B-77\",\"waybill\":\"WB555\",\"scan_type\":\"OFD\",\"scan_time\":\"29-12-2026 15:00:00\"}";

    private final WebhookVerifier verifier = new WebhookVerifier(List.of(SECRET, OLD_SECRET), Duration.ofMinutes(5), CLOCK);

    private static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    private static long now() {
        return NOW.getEpochSecond();
    }

    @Test
    void aCorrectlySignedFreshMessageIsValid() {
        assertThat(verifier.verify(WebhookVerifier.sign(SECRET, now(), bytes(BODY)), bytes(BODY))).isEqualTo(Result.VALID);
    }

    @Test
    void changingOneCharacterOfTheBodyBreaksTheSignature() {
        String header = WebhookVerifier.sign(SECRET, now(), bytes(BODY));
        assertThat(verifier.verify(header, bytes(BODY.replace("OFD", "DLVD")))).isEqualTo(Result.BAD_SIGNATURE);
    }

    @Test
    void reformattedJsonFailsSoWeMustVerifyTheRawBytes() {
        String header = WebhookVerifier.sign(SECRET, now(), bytes(BODY));
        String sameDataPrettyPrinted = BODY.replace(",", ", ");
        assertThat(verifier.verify(header, bytes(sameDataPrettyPrinted))).isEqualTo(Result.BAD_SIGNATURE);
    }

    @Test
    void aReplayedOldMessageIsRejected() {
        long tenMinutesAgo = now() - 600;
        assertThat(verifier.verify(WebhookVerifier.sign(SECRET, tenMinutesAgo, bytes(BODY)), bytes(BODY)))
                .isEqualTo(Result.TOO_OLD);
    }

    @Test
    void thePreviousSecretStillWorksDuringRotation() {
        assertThat(verifier.verify(WebhookVerifier.sign(OLD_SECRET, now(), bytes(BODY)), bytes(BODY))).isEqualTo(Result.VALID);
        assertThat(verifier.verify(WebhookVerifier.sign("whsec_someone_else", now(), bytes(BODY)), bytes(BODY)))
                .isEqualTo(Result.BAD_SIGNATURE);
    }

    @Test
    void garbageHeadersAreMalformedNotExceptions() {
        assertThat(verifier.verify(null, bytes(BODY))).isEqualTo(Result.MALFORMED);
        assertThat(verifier.verify("t=abc,v1=00", bytes(BODY))).isEqualTo(Result.MALFORMED);
        assertThat(verifier.verify("t=1,v1=not-hex", bytes(BODY))).isEqualTo(Result.MALFORMED);
        assertThat(verifier.verify("v1=00ff", bytes(BODY))).isEqualTo(Result.MALFORMED);
        // A timestamp beyond what Instant can hold used to throw DateTimeException: a 500 any caller could trigger.
        assertThat(verifier.verify("t=9223372036854775807,v1=00ff", bytes(BODY))).isEqualTo(Result.MALFORMED);
        assertThat(verifier.verify("t=1,v1=00,v1=00,v1=00,v1=00,v1=00", bytes(BODY))).isEqualTo(Result.MALFORMED);
    }

    @Test
    void oneVerifierIsSafeToShareAcrossManyVirtualThreads() throws Exception {
        String header = WebhookVerifier.sign(SECRET, now(), bytes(BODY));
        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var results = new java.util.ArrayList<java.util.concurrent.Future<Result>>();
            for (int i = 0; i < 2_000; i++) {
                results.add(executor.submit(() -> verifier.verify(header, bytes(BODY))));
            }
            for (var r : results) {
                assertThat(r.get()).isEqualTo(Result.VALID);
            }
        }
    }

    @Test
    void anOversizedBodyIsRefusedBeforeAnyHmacWork() {
        WebhookReceiver receiver = new WebhookReceiver(Map.of("courier-b", verifier));
        byte[] huge = new byte[WebhookReceiver.MAX_BODY_BYTES + 1];
        assertThat(receiver.receive("courier-b", JSON_TYPE, "t=1,v1=00", huge).status()).isEqualTo(413);
        assertThat(receiver.inbox()).isEmpty();
    }

    @Test
    void endToEndTheReceiverAnswersFastAndTheProcessorUpdatesTheShipment() {
        WebhookReceiver receiver = new WebhookReceiver(Map.of("courier-b", verifier));
        ShipmentTracker tracker = new ShipmentTracker();
        InboxProcessor processor = new InboxProcessor(
                new Normalizer(List.of(new CourierATranslator(), new CourierBTranslator(), new CourierCTranslator())),
                new EventValidator(CLOCK), tracker);

        String header = WebhookVerifier.sign(SECRET, now(), bytes(BODY));
        assertThat(receiver.receive("courier-b", JSON_TYPE, header, bytes(BODY)).status()).isEqualTo(202);
        assertThat(receiver.receive("courier-b", JSON_TYPE, header, bytes(BODY)).status()).isEqualTo(202);   // partner retried
        assertThat(tracker.find("courier-b", "WB555")).isEmpty();      // nothing done yet: we only stored it

        assertThat(processor.drain(receiver)).isEqualTo(1);           // the retry was a duplicate
        assertThat(tracker.find("courier-b", "WB555").orElseThrow().status()).isEqualTo(ShipmentStatus.OUT_FOR_DELIVERY);
    }

    @Test
    void forgedAndUnknownPartnerMessagesNeverReachTheInbox() {
        WebhookReceiver receiver = new WebhookReceiver(Map.of("courier-b", verifier));
        String forged = WebhookVerifier.sign("guess", now(), bytes(BODY));
        assertThat(receiver.receive("courier-b", JSON_TYPE, forged, bytes(BODY)).status()).isEqualTo(401);
        assertThat(receiver.receive("courier-q", JSON_TYPE, forged, bytes(BODY)).status()).isEqualTo(404);
        assertThat(receiver.inbox()).isEmpty();
    }

    @Test
    void aValidButUnreadableMessageIsParkedWithItsReason() {
        WebhookReceiver receiver = new WebhookReceiver(Map.of("courier-b", verifier));
        InboxProcessor processor = new InboxProcessor(new Normalizer(List.of(new CourierBTranslator())),
                new EventValidator(CLOCK), new ShipmentTracker());
        String noWaybill = "{\"scan_id\":\"B-78\",\"scan_type\":\"OFD\",\"scan_time\":\"29-12-2026 15:00:00\"}";
        receiver.receive("courier-b", JSON_TYPE, WebhookVerifier.sign(SECRET, now(), bytes(noWaybill)), bytes(noWaybill));
        String notJson = "<html>oops</html>";
        receiver.receive("courier-b", JSON_TYPE, WebhookVerifier.sign(SECRET, now(), bytes(notJson)), bytes(notJson));
        String jsonNull = "null";                       // valid JSON, but not an object: used to crash the processor
        receiver.receive("courier-b", JSON_TYPE, WebhookVerifier.sign(SECRET, now(), bytes(jsonNull)), bytes(jsonNull));

        assertThat(processor.drain(receiver)).isZero();
        assertThat(processor.parkingLot()).hasSize(3);
        assertThat(processor.parkingLot().get(0).reason()).contains("waybill");
    }

    @Test
    void theGateRefusesWrongContentType() {
        WebhookReceiver receiver = new WebhookReceiver(Map.of("courier-b", verifier));
        String header = WebhookVerifier.sign(SECRET, now(), bytes(BODY));
        assertThat(receiver.receive("courier-b", "text/plain", header, bytes(BODY)).status()).isEqualTo(415);
        assertThat(receiver.receive("courier-b", null, header, bytes(BODY)).status()).isEqualTo(415);
    }

    @Test
    void thePartnerQuotaIsCheckedOnlyAfterTheSignature() {
        WebhookReceiver receiver = new WebhookReceiver(Map.of("courier-b", verifier), 1, 3, CLOCK);
        String forged = WebhookVerifier.sign("guess", now(), bytes(BODY));
        for (int i = 0; i < 50; i++) {        // an attacker floods us with forged requests...
            assertThat(receiver.receive("courier-b", JSON_TYPE, forged, bytes(BODY)).status()).isEqualTo(401);
        }
        String genuine = WebhookVerifier.sign(SECRET, now(), bytes(BODY));
        for (int i = 0; i < 3; i++) {         // ...and the real partner still gets its full burst
            assertThat(receiver.receive("courier-b", JSON_TYPE, genuine, bytes(BODY)).status()).isEqualTo(202);
        }
        assertThat(receiver.receive("courier-b", JSON_TYPE, genuine, bytes(BODY)).status()).isEqualTo(429);
    }

    @Test
    void anEventThatFailsValidationIsParkedNotApplied() {
        WebhookReceiver receiver = new WebhookReceiver(Map.of("courier-b", verifier));
        ShipmentTracker tracker = new ShipmentTracker();
        InboxProcessor processor = new InboxProcessor(new Normalizer(List.of(new CourierBTranslator())),
                new EventValidator(CLOCK), tracker);
        String from2019 = "{\"scan_id\":\"B-90\",\"waybill\":\"WB777\",\"scan_type\":\"DLVD\",\"scan_time\":\"01-01-2019 10:00:00\"}";
        receiver.receive("courier-b", JSON_TYPE, WebhookVerifier.sign(SECRET, now(), bytes(from2019)), bytes(from2019));

        assertThat(processor.drain(receiver)).isZero();
        assertThat(tracker.find("courier-b", "WB777")).isEmpty();
        assertThat(processor.parkingLot()).singleElement()
                .extracting(InboxProcessor.Parked::reason).asString().contains("occurredAt");
    }
}
