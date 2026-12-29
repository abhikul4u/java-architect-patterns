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

    /** Current view of one shipment, and the event ids already seen for it. */
    public record Shipment(String key, ShipmentStatus status, Instant asOf, Set<String> seenEventIds) {

        public Shipment {
            seenEventIds = Set.copyOf(seenEventIds);
        }

        /**
         * The first event we hear about. If its status is unknown we don't invent one: the shipment
         * is UNKNOWN with no time yet, so the next real event, even an earlier one, still applies.
         */
        static Shipment first(String key, ShipmentEvent e) {
            if (e.status() == ShipmentStatus.UNKNOWN) {
                return new Shipment(key, ShipmentStatus.UNKNOWN, Instant.MIN, Set.of(e.eventId()));
            }
            return new Shipment(key, e.status(), e.occurredAt(), Set.of(e.eventId()));
        }

        boolean seen(String eventId) {
            return seenEventIds.contains(eventId);
        }

        /** Records the event id without changing the status: kept for history and review. */
        Shipment remember(ShipmentEvent e) {
            return new Shipment(key, status, asOf, with(e.eventId()));
        }

        Shipment moveTo(ShipmentEvent e) {
            return new Shipment(key, e.status(), e.occurredAt(), with(e.eventId()));
        }

        private Set<String> with(String eventId) {
            Set<String> s = new HashSet<>(seenEventIds);
            s.add(eventId);
            return s;
        }
    }

    private final ConcurrentHashMap<String, Shipment> shipments = new ConcurrentHashMap<>();

    public Outcome apply(ShipmentEvent e) {
        String key = e.partner() + ":" + e.trackingId();      // tracking numbers are only unique per courier
        Outcome[] result = new Outcome[1];
        // compute() runs atomically per key, so two webhooks for one shipment can't interleave.
        shipments.compute(key, (k, current) -> {
            if (current == null) {
                result[0] = e.status() == ShipmentStatus.UNKNOWN ? Outcome.NEEDS_REVIEW : Outcome.APPLIED;
                return Shipment.first(k, e);
            }
            if (current.seen(e.eventId())) {
                result[0] = Outcome.DUPLICATE;
                return current;
            }
            if (e.status() == ShipmentStatus.UNKNOWN) {
                result[0] = Outcome.NEEDS_REVIEW;                  // kept for a person, status unchanged
                return current.remember(e);
            }
            if (e.occurredAt().isBefore(current.asOf())) {
                result[0] = Outcome.OLDER_THAN_CURRENT;            // arrived late; history only, no alert
                return current.remember(e);
            }
            if (current.status().isTerminal()) {
                result[0] = Outcome.AFTER_FINAL_STATE;             // newer than "delivered": a person checks
                return current.remember(e);
            }
            result[0] = Outcome.APPLIED;
            return current.moveTo(e);                              // latest by time wins, not latest to arrive
        });
        return result[0];
    }

    public Optional<Shipment> find(String partner, String trackingId) {
        return Optional.ofNullable(shipments.get(partner + ":" + trackingId));
    }
}
