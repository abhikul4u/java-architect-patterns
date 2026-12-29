package io.github.abhikul4u.patterns.integrating.tracking;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;
import io.github.abhikul4u.patterns.integrating.canonical.ShipmentStatus;

import java.time.Instant;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The domain side: keeps each shipment's current status from canonical events only.
 *
 * <p>It never sees a courier's format. Three facts about the real world shape it:
 * <ul>
 *   <li>Partners resend: the same event can arrive twice, so we keep event ids and drop repeats.</li>
 *   <li>Partners reorder: "delivered" can arrive before "out for delivery", so the latest
 *       {@code occurredAt} wins, not the latest to arrive.</li>
 *   <li>Partners make mistakes: nothing moves a shipment out of a final state automatically.</li>
 * </ul>
 * In production the state lives in a database row, updated with a version check; the rules don't change.
 */
public final class ShipmentTracker {

    public enum Outcome { APPLIED, DUPLICATE, OLDER_THAN_CURRENT, AFTER_FINAL_STATE, NEEDS_REVIEW }

    /** Current view of one shipment. */
    public record Shipment(String key, ShipmentStatus status, Instant asOf, Set<String> seenEventIds) {
    }

    private final ConcurrentHashMap<String, Shipment> shipments = new ConcurrentHashMap<>();

    public Outcome apply(ShipmentEvent e) {
        String key = e.partner() + ":" + e.trackingId();      // tracking numbers are only unique per courier
        String eventKey = e.eventId();
        Outcome[] result = new Outcome[1];
        // compute() runs atomically per key, so two webhooks for one shipment can't interleave.
        shipments.compute(key, (k, current) -> {
            if (current == null) {
                result[0] = e.status() == ShipmentStatus.UNKNOWN ? Outcome.NEEDS_REVIEW : Outcome.APPLIED;
                ShipmentStatus first = e.status() == ShipmentStatus.UNKNOWN ? ShipmentStatus.BOOKED : e.status();
                return new Shipment(k, first, e.occurredAt(), Set.of(eventKey));
            }
            if (current.seenEventIds().contains(eventKey)) {
                result[0] = Outcome.DUPLICATE;
                return current;
            }
            Set<String> seen = new HashSet<>(current.seenEventIds());
            seen.add(eventKey);
            Set<String> seenNow = Set.copyOf(seen);
            if (e.status() == ShipmentStatus.UNKNOWN) {
                result[0] = Outcome.NEEDS_REVIEW;                  // kept for a person, status unchanged
                return new Shipment(k, current.status(), current.asOf(), seenNow);
            }
            if (current.status().isTerminal()) {
                result[0] = Outcome.AFTER_FINAL_STATE;             // e.g. "in transit" after "delivered"
                return new Shipment(k, current.status(), current.asOf(), seenNow);
            }
            if (e.occurredAt().isBefore(current.asOf())) {
                result[0] = Outcome.OLDER_THAN_CURRENT;            // arrived late; history only
                return new Shipment(k, current.status(), current.asOf(), seenNow);
            }
            result[0] = Outcome.APPLIED;
            return new Shipment(k, e.status(), e.occurredAt(), seenNow);
        });
        return result[0];
    }

    public Optional<Shipment> find(String partner, String trackingId) {
        return Optional.ofNullable(shipments.get(partner + ":" + trackingId));
    }
}
