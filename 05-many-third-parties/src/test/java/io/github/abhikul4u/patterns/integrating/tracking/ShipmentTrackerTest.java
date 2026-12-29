package io.github.abhikul4u.patterns.integrating.tracking;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;
import io.github.abhikul4u.patterns.integrating.canonical.ShipmentStatus;
import io.github.abhikul4u.patterns.integrating.tracking.ShipmentTracker.Outcome;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ShipmentTrackerTest {

    private final ShipmentTracker tracker = new ShipmentTracker();

    private static ShipmentEvent event(String id, ShipmentStatus status, String time) {
        return new ShipmentEvent(id, "courier-b", "WB1", status, Instant.parse(time), "", status.name());
    }

    @Test
    void theSameEventTwiceCountsOnce() {
        assertThat(tracker.apply(event("e1", ShipmentStatus.PICKED_UP, "2026-12-29T04:00:00Z"))).isEqualTo(Outcome.APPLIED);
        assertThat(tracker.apply(event("e1", ShipmentStatus.PICKED_UP, "2026-12-29T04:00:00Z"))).isEqualTo(Outcome.DUPLICATE);
    }

    @Test
    void theLatestEventByTimeWinsNotTheLatestToArrive() {
        tracker.apply(event("e1", ShipmentStatus.PICKED_UP, "2026-12-29T04:00:00Z"));
        tracker.apply(event("e3", ShipmentStatus.OUT_FOR_DELIVERY, "2026-12-29T08:00:00Z"));
        // "In transit" from 06:00 arrives last; it must not pull the shipment back.
        assertThat(tracker.apply(event("e2", ShipmentStatus.IN_TRANSIT, "2026-12-29T06:00:00Z")))
                .isEqualTo(Outcome.OLDER_THAN_CURRENT);
        assertThat(tracker.find("courier-b", "WB1").orElseThrow().status()).isEqualTo(ShipmentStatus.OUT_FOR_DELIVERY);
    }

    @Test
    void nothingMovesAShipmentOutOfAFinalState() {
        tracker.apply(event("e1", ShipmentStatus.DELIVERED, "2026-12-29T09:35:00Z"));
        assertThat(tracker.apply(event("e2", ShipmentStatus.IN_TRANSIT, "2026-12-29T10:00:00Z")))
                .isEqualTo(Outcome.AFTER_FINAL_STATE);
        assertThat(tracker.find("courier-b", "WB1").orElseThrow().status()).isEqualTo(ShipmentStatus.DELIVERED);
    }

    @Test
    void anUnknownStatusGoesToReviewAndChangesNothing() {
        tracker.apply(event("e1", ShipmentStatus.IN_TRANSIT, "2026-12-29T06:00:00Z"));
        assertThat(tracker.apply(event("e2", ShipmentStatus.UNKNOWN, "2026-12-29T07:00:00Z"))).isEqualTo(Outcome.NEEDS_REVIEW);
        assertThat(tracker.find("courier-b", "WB1").orElseThrow().status()).isEqualTo(ShipmentStatus.IN_TRANSIT);
    }

    @Test
    void trackingNumbersFromDifferentCouriersNeverCollide() {
        tracker.apply(event("e1", ShipmentStatus.DELIVERED, "2026-12-29T09:35:00Z"));
        tracker.apply(new ShipmentEvent("x1", "courier-a", "WB1", ShipmentStatus.PICKED_UP,
                Instant.parse("2026-12-29T09:00:00Z"), "", "2"));
        assertThat(tracker.find("courier-a", "WB1").orElseThrow().status()).isEqualTo(ShipmentStatus.PICKED_UP);
    }

    @Test
    void anUnknownFirstEventDoesNotInventAStatusOrBlockEarlierUpdates() {
        assertThat(tracker.apply(event("e1", ShipmentStatus.UNKNOWN, "2026-12-29T10:00:00Z"))).isEqualTo(Outcome.NEEDS_REVIEW);
        assertThat(tracker.find("courier-b", "WB1").orElseThrow().status()).isEqualTo(ShipmentStatus.UNKNOWN);
        // A real update from earlier in the day arrives next; it must still count.
        assertThat(tracker.apply(event("e0", ShipmentStatus.PICKED_UP, "2026-12-29T09:00:00Z"))).isEqualTo(Outcome.APPLIED);
        assertThat(tracker.find("courier-b", "WB1").orElseThrow().status()).isEqualTo(ShipmentStatus.PICKED_UP);
    }

    @Test
    void aLateOlderEventAfterDeliveryIsHistoryNotAnAlert() {
        tracker.apply(event("e2", ShipmentStatus.DELIVERED, "2026-12-29T09:35:00Z"));
        assertThat(tracker.apply(event("e1", ShipmentStatus.OUT_FOR_DELIVERY, "2026-12-29T08:00:00Z")))
                .isEqualTo(Outcome.OLDER_THAN_CURRENT);
    }
}
