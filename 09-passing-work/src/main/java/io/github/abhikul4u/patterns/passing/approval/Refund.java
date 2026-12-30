package io.github.abhikul4u.patterns.passing.approval;

/** A refund waiting for approval. Amounts are in paise. */
public record Refund(String refundId, String paymentId, String requestedBy, long amountPaise) {
    public Refund {
        for (String value : new String[] {refundId, paymentId, requestedBy}) {
            if (value == null || value.isBlank()) throw new IllegalArgumentException("refund ids and requester are required");
        }
        if (amountPaise <= 0) throw new IllegalArgumentException("amount must be positive");
    }
}
