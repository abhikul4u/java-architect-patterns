package io.github.abhikul4u.patterns.telling.events;

import java.time.Instant;
import java.util.Objects;

/**
 * What the payments platform tells others. Events are immutable records that say what happened,
 * in the past tense, and carry ids rather than personal data: they fan out to many readers, so a
 * receipt service that needs the payer's phone number looks it up with its own permission.
 */
public sealed interface PaymentEvent permits PaymentEvent.Captured, PaymentEvent.Refunded, PaymentEvent.Failed {

    String eventId();

    String paymentId();

    String merchantId();

    Instant at();

    enum Method { UPI, CARD, NETBANKING }

    /** Money was taken from the payer for this merchant. */
    record Captured(String eventId, String paymentId, String merchantId, long amountPaise, Method method, Instant at)
            implements PaymentEvent {
        public Captured {
            Checks.ids(eventId, paymentId, merchantId, at);
            Checks.positive(amountPaise);
            Objects.requireNonNull(method, "method");
        }
    }

    /** Money went back to the payer. */
    record Refunded(String eventId, String paymentId, String merchantId, long amountPaise, Instant at)
            implements PaymentEvent {
        public Refunded {
            Checks.ids(eventId, paymentId, merchantId, at);
            Checks.positive(amountPaise);
        }
    }

    /** The payment did not go through. The reason is a short code, never free text. */
    record Failed(String eventId, String paymentId, String merchantId, String reasonCode, Instant at)
            implements PaymentEvent {
        public Failed {
            Checks.ids(eventId, paymentId, merchantId, at);
            Checks.reasonCode(reasonCode);
        }
    }
}
