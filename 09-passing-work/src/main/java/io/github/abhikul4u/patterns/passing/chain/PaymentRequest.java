package io.github.abhikul4u.patterns.passing.chain;

/** A payment waiting for a risk decision. Amounts are in paise. */
public record PaymentRequest(String paymentId, String merchantId, String payerId,
                             String merchantCategory, long amountPaise) {
    public PaymentRequest {
        requireText(paymentId, "paymentId");
        requireText(merchantId, "merchantId");
        requireText(payerId, "payerId");
        requireText(merchantCategory, "merchantCategory");
        if (amountPaise <= 0) throw new IllegalArgumentException("amount must be positive");
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " is required");
    }
}
