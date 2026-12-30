package io.github.abhikul4u.patterns.lookalikes.state;

/** Something that happened to a payment, from the bank, the merchant or an operator. */
public sealed interface PaymentEvent
        permits PaymentEvent.Authorize, PaymentEvent.Decline, PaymentEvent.Capture,
                PaymentEvent.Cancel, PaymentEvent.Refund {

    record Authorize(String authCode) implements PaymentEvent {
        public Authorize {
            if (authCode == null || authCode.isBlank()) {
                throw new IllegalArgumentException("an authorization needs an auth code");
            }
        }
    }

    record Decline(String reason) implements PaymentEvent {
        public Decline {
            if (reason == null || reason.isBlank()) {
                throw new IllegalArgumentException("a decline needs a reason");
            }
        }
    }

    record Capture(long amountPaise) implements PaymentEvent {
    }

    record Cancel() implements PaymentEvent {
    }

    record Refund(long amountPaise) implements PaymentEvent {
    }

    default String name() {
        return getClass().getSimpleName().toUpperCase();
    }
}
