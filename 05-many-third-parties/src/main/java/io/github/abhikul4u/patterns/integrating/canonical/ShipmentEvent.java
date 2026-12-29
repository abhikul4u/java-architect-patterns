package io.github.abhikul4u.patterns.integrating.canonical;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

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
 *
 * <p>Two kinds of rule, on purpose. The constructor enforces invariants that must hold for any
 * {@code ShipmentEvent} anywhere (no nulls, no blank tracking id). The annotations are the gate for
 * data arriving from partners: plausibility and format rules, checked by a Bean Validation
 * {@code Validator} after translation, with failures parked instead of thrown.
 */
public record ShipmentEvent(
        @NotBlank @Size(max = 64) String eventId,
        String partner,
        @TrackingId String trackingId,
        ShipmentStatus status,
        @PlausibleEventTime Instant occurredAt,
        @Size(max = 120) String location,
        @Size(max = 120) String partnerStatus) {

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
