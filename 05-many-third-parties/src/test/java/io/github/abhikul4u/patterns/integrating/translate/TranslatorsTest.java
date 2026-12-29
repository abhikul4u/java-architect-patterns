package io.github.abhikul4u.patterns.integrating.translate;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;
import io.github.abhikul4u.patterns.integrating.canonical.ShipmentStatus;
import io.github.abhikul4u.patterns.integrating.partners.couriera.CourierAPayloads;
import io.github.abhikul4u.patterns.integrating.partners.courierb.CourierBPayloads;
import io.github.abhikul4u.patterns.integrating.partners.courierc.CourierCPayloads;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TranslatorsTest {

    private static final Instant DELIVERED_AT = Instant.parse("2026-12-29T09:35:00Z");   // 15:05 IST

    private final Normalizer normalizer = new Normalizer(List.of(
            new CourierATranslator(), new CourierBTranslator(), new CourierCTranslator()));

    @Test
    void threeCouriersSayingDeliveredBecomeTheSameCanonicalEvent() {
        ShipmentEvent a = normalizer.normalize("courier-a",
                CourierAPayloads.sample("A-1", "AWB1", "7", DELIVERED_AT.toEpochMilli(), "Pune Hub"));
        ShipmentEvent b = normalizer.normalize("courier-b",
                CourierBPayloads.sample("B-1", "WB1", "DLVD", "29-12-2026 15:05:00", "Nagpur"));
        ShipmentEvent c = normalizer.normalize("courier-c",
                CourierCPayloads.v2("C-1", "CT1", "DELIVERED", null, "2026-12-29T15:05:00+05:30"));

        assertThat(List.of(a, b, c)).extracting(ShipmentEvent::status).containsOnly(ShipmentStatus.DELIVERED);
        assertThat(List.of(a, b, c)).extracting(ShipmentEvent::occurredAt).containsOnly(DELIVERED_AT);
        assertThat(List.of(a, b, c)).extracting(ShipmentEvent::partnerStatus).containsExactly("7", "DLVD", "DELIVERED");
    }

    @Test
    void courierBLocalTimeIsReadAsIndianStandardTime() {
        ShipmentEvent b = new CourierBTranslator().translate(
                CourierBPayloads.sample("B-2", "WB2", "OFD", "29-12-2026 09:05:00", "Nagpur"));
        assertThat(b.occurredAt()).isEqualTo(Instant.parse("2026-12-29T03:35:00Z"));
    }

    @Test
    void aStatusWeHaveNeverSeenIsKeptAsUnknownNotDropped() {
        ShipmentEvent e = new CourierATranslator().translate(
                CourierAPayloads.sample("A-2", "AWB2", "42", DELIVERED_AT.toEpochMilli(), ""));
        assertThat(e.status()).isEqualTo(ShipmentStatus.UNKNOWN);
        assertThat(e.partnerStatus()).isEqualTo("42");      // support can see what the partner said
    }

    @Test
    void aMissingRequiredFieldIsRejectedWithAClearReason() {
        Map<String, String> noAwb = Map.of("id", "A-3", "status_code", "7", "ts", "1");
        assertThatThrownBy(() -> new CourierATranslator().translate(noAwb))
                .isInstanceOf(TranslationException.class).hasMessageContaining("awb");
    }

    @Test
    void aMissingOptionalFieldIsFine() {
        Map<String, String> noHub = Map.of("id", "A-4", "awb", "AWB4", "status_code", "2", "ts", "1");
        assertThat(new CourierATranslator().translate(noHub).location()).isEmpty();
    }

    @Test
    void courierCVersionOneAndTwoBothWork() {
        CourierCTranslator t = new CourierCTranslator();
        ShipmentEvent v1 = t.translate(CourierCPayloads.v1("C-2", "CT2", "failed", "2026-12-29T10:00:00+05:30"));
        ShipmentEvent v2 = t.translate(CourierCPayloads.v2("C-3", "CT2", "ATTEMPT_FAILED", "CUSTOMER_NOT_AVAILABLE",
                "2026-12-29T10:00:00+05:30"));
        assertThat(v1.status()).isEqualTo(ShipmentStatus.DELIVERY_FAILED);
        assertThat(v2.status()).isEqualTo(ShipmentStatus.DELIVERY_FAILED);
        assertThat(v2.partnerStatus()).isEqualTo("ATTEMPT_FAILED:CUSTOMER_NOT_AVAILABLE");
    }

    @Test
    void anUnknownSchemaVersionIsRejectedNotGuessed() {
        Map<String, String> v3 = Map.of("schema_version", "3", "event_id", "C-4", "tracking_number", "CT4",
                "status", "DELIVERED", "time", "2026-12-29T10:00:00+05:30");
        assertThatThrownBy(() -> new CourierCTranslator().translate(v3))
                .isInstanceOf(TranslationException.class).hasMessageContaining("schema_version 3");
    }

    @Test
    void theNormalizerRefusesPartnersItDoesNotKnow() {
        assertThatThrownBy(() -> normalizer.normalize("courier-z", Map.of()))
                .isInstanceOf(TranslationException.class);
    }

    @Test
    void twoTranslatorsForOnePartnerFailAtStartup() {
        assertThatThrownBy(() -> new Normalizer(List.of(new CourierATranslator(), new CourierATranslator())))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anImpossibleDateIsRejectedNotQuietlyMovedTo28February() {
        assertThatThrownBy(() -> new CourierBTranslator().translate(
                CourierBPayloads.sample("B-3", "WB3", "OFD", "30-02-2026 09:05:00", "Nagpur")))
                .isInstanceOf(TranslationException.class).hasMessageContaining("scan_time");
    }
}
