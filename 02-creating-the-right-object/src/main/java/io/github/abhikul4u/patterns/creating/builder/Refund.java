package io.github.abhikul4u.patterns.creating.builder;

import java.util.Objects;

/**
 * The simplest correct option, and often enough: a record with validation in its compact constructor.
 *
 * <p>Three required fields and nothing optional do not need a builder. Every way of creating a
 * {@code Refund}, including JSON libraries that use the canonical constructor, runs these checks.
 */
public record Refund(String paymentId, long amountPaise, String reason) {

    public Refund {
        Objects.requireNonNull(paymentId, "paymentId");
        Objects.requireNonNull(reason, "reason");
        if (amountPaise <= 0) {
            throw new IllegalArgumentException("refund amount must be positive");
        }
        reason = reason.strip();   // normalize once, at the door
    }

    /** A "wither": records are immutable, so a change returns a new value. */
    public Refund withAmountPaise(long newAmountPaise) {
        return new Refund(paymentId, newAmountPaise, reason);
    }
}
