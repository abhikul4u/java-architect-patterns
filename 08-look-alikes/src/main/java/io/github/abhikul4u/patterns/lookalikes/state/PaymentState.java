package io.github.abhikul4u.patterns.lookalikes.state;

/**
 * Where a card payment is in its life. Each state carries only the data that is true in it: an
 * auth code exists once authorized, a refunded amount once captured. A payment can't be "captured
 * with no captured amount", because no such record exists.
 */
public sealed interface PaymentState
        permits PaymentState.Created, PaymentState.Authorized, PaymentState.Captured,
                PaymentState.Refunded, PaymentState.Voided, PaymentState.Failed {

    record Created(long amountPaise) implements PaymentState {
        public Created {
            if (amountPaise <= 0) {
                throw new IllegalArgumentException("amount must be positive");
            }
        }
    }

    record Authorized(long amountPaise, String authCode) implements PaymentState {
    }

    /** Captured, possibly partly refunded. */
    record Captured(long capturedPaise, long refundedPaise) implements PaymentState {
        public long refundablePaise() {
            return capturedPaise - refundedPaise;
        }
    }

    /** Fully refunded. Final. */
    record Refunded(long capturedPaise) implements PaymentState {
    }

    /** Authorization released before capture. Final. */
    record Voided(long amountPaise) implements PaymentState {
    }

    /** Declined. Final. */
    record Failed(String reason) implements PaymentState {
    }

    default String name() {
        return getClass().getSimpleName().toUpperCase();
    }
}
