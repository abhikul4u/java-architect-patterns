package io.github.abhikul4u.patterns.lookalikes.state;

import java.time.Instant;

/**
 * Audit of every attempt to change a payment, including refused ones: a second refund that was
 * blocked is exactly what a fraud or dispute review needs to see. Amounts are in the states;
 * nothing here identifies a card or a customer.
 */
public record TransitionRecord(String paymentId, long version, Instant at, String actor, String eventId,
                               String event, String from, String to, Outcome outcome) {

    public enum Outcome { APPLIED, DUPLICATE, REFUSED }
}
