package io.github.abhikul4u.patterns.connecting.core;

import java.util.Objects;

/** The domain's own view of a payment: our identifiers, paise, our statuses. No vendor types. */
public record Payment(String paymentId, String orderId, long amountPaise, Status status, String bankReference) {

    public enum Status { PENDING, APPROVED, DECLINED, FAILED_RETRYABLE }

    public Payment {
        Objects.requireNonNull(paymentId, "paymentId");
        Objects.requireNonNull(orderId, "orderId");
        Objects.requireNonNull(status, "status");
        if (amountPaise <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }

    public Payment withOutcome(Status newStatus, String reference) {
        return new Payment(paymentId, orderId, amountPaise, newStatus, reference);
    }
}
