package io.github.abhikul4u.patterns.integrating.validate;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;
import io.github.abhikul4u.patterns.integrating.canonical.ShipmentStatus;
import io.github.abhikul4u.patterns.integrating.partners.couriera.CourierAPayloads;
import io.github.abhikul4u.patterns.integrating.translate.CourierATranslator;
import io.github.abhikul4u.patterns.integrating.translate.Corrections;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class ValidationAndCorrectionsTest {

    private static final Instant NOW = Instant.parse("2026-12-29T10:00:00Z");
    private static final EventValidator VALIDATOR = new EventValidator(Clock.fixed(NOW, ZoneOffset.UTC));

    @AfterAll
    static void close() {
        VALIDATOR.close();
    }

    private static ShipmentEvent event(String trackingId, Instant at) {
        return new ShipmentEvent("e1", "courier-b", trackingId, ShipmentStatus.IN_TRANSIT, at, "Nagpur", "ITR");
    }

    @Test
    void aNormalEventPasses() {
        assertThat(VALIDATOR.problems(event("WB55512345", NOW.minusSeconds(60)))).isEmpty();
    }

    @Test
    void customTrackingIdConstraintRejectsMarkupAndJunk() {
        assertThat(VALIDATOR.problems(event("<B>WB1</B>", NOW))).containsExactly("trackingId is not a valid tracking number");
        assertThat(VALIDATOR.problems(event("X", NOW))).hasSize(1);
    }

    @Test
    void customTimeConstraintAllowsClockSkewButNotNonsense() {
        assertThat(VALIDATOR.problems(event("WB55512345", NOW.plusSeconds(300)))).isEmpty();     // 5 minutes ahead: skew
        assertThat(VALIDATOR.problems(event("WB55512345", NOW.plusSeconds(3600)))).hasSize(1);   // an hour ahead: wrong zone?
        assertThat(VALIDATOR.problems(event("WB55512345", Instant.EPOCH))).hasSize(1);           // 1970: seconds as millis
    }

    @Test
    void severalProblemsAreAllReportedAtOnce() {
        ShipmentEvent bad = new ShipmentEvent("e1", "courier-b", "bad id", ShipmentStatus.IN_TRANSIT, Instant.EPOCH,
                "x".repeat(500), "ITR");
        assertThat(VALIDATOR.problems(bad)).hasSize(3);
    }

    @Test
    void correctionsFixFormattingOnly() {
        assertThat(Corrections.trackingId(" wb 5551 2345 ")).isEqualTo("WB55512345");
        assertThat(Corrections.location("  Pune   Hub ")).isEqualTo("Pune Hub");
        assertThat(Corrections.location(null)).isEmpty();
    }

    @Test
    void courierASecondsInAMillisecondsFieldAreCorrected() {
        long seconds = Instant.parse("2026-12-29T09:35:00Z").getEpochSecond();
        ShipmentEvent e = new CourierATranslator().translate(CourierAPayloads.sample("A-7", "awb 1234 5678", "7", seconds, " Pune  Hub "));
        assertThat(e.occurredAt()).isEqualTo(Instant.parse("2026-12-29T09:35:00Z"));
        assertThat(e.trackingId()).isEqualTo("AWB12345678");
        assertThat(e.location()).isEqualTo("Pune Hub");
        assertThat(VALIDATOR.problems(e)).isEmpty();
    }
}
