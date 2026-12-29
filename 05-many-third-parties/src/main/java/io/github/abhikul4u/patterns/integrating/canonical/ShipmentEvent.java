package io.github.abhikul4u.patterns.integrating.canonical;

import java.time.Instant;
import java.util.Objects;

/**
 * Canonical Data Model: one shipment update, in our language, whichever courier sent it.
 *
 * <p>Keep it small. It holds what the business uses today (status, time, where), plus the
 * partner's raw status for support and audit. It is not a union of every field every courier
 * sends; that road ends in a 200-field object nobody understands.
 *
 * @param eventId       the partner's unique id for this update, used to drop duplicates
 * @param partner       which courier sent it, for example {@code "courier-a"}
 * @param trackingId    the courier's tracking number (AWB or waybill)
 * @param status        our status
 * @param occurredAt    when it happened, always as an {@link Instant} (UTC), never local time
 * @param location      free text such as a hub or city; may be empty, never null
 * @param partnerStatus the partner's own status text, kept for support and audit
 */
public record ShipmentEvent(
        String eventId,
        String partner,
        String trackingId,
        ShipmentStatus status,
        Instant occurredAt,
        String location,
        String partnerStatus) {

    public ShipmentEvent {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(partner, "partner");
        Objects.requireNonNull(trackingId, "trackingId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(occurredAt, "occurredAt");
        location = location == null ? "" : location;
        partnerStatus = partnerStatus == null ? "" : partnerStatus;
        if (trackingId.isBlank()) {
            throw new IllegalArgumentException("trackingId must not be blank");
        }
    }
}
