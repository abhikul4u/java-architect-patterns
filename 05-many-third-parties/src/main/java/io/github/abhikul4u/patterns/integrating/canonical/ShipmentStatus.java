package io.github.abhikul4u.patterns.integrating.canonical;

/**
 * Our own shipment statuses: the vocabulary of the Canonical Data Model.
 *
 * <p>Every courier has its own list (numeric codes, short text, long text). Each one is mapped to
 * this list once, at the boundary. The rest of the platform only ever sees these values.
 *
 * <p>{@link #UNKNOWN} is deliberate. A partner will one day send a status we have never seen; we
 * keep the event, mark it unknown and raise an alert, rather than drop it or crash.
 */
public enum ShipmentStatus {
    BOOKED,
    PICKED_UP,
    IN_TRANSIT,
    OUT_FOR_DELIVERY,
    DELIVERED,
    DELIVERY_FAILED,
    RETURN_TO_ORIGIN,
    RETURNED,
    UNKNOWN;

    /** Final states: nothing after these can move the shipment on. */
    public boolean isTerminal() {
        return this == DELIVERED || this == RETURNED;
    }
}
