package io.github.abhikul4u.patterns.creating.builder;

import io.github.abhikul4u.patterns.creating.factory.PaymentMethod;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Builder: an immutable object with four required fields and several optional ones.
 *
 * <p>Business need: a payment request has a merchant, an amount, a currency and a method (required),
 * plus a customer email, notes, metadata for the merchant's own systems and an idempotency key
 * (optional). A constructor with eight parameters, several of them {@code String} or {@code long},
 * invites swapped arguments that still compile. A builder names every value.
 *
 * <p>The rule that matters most: {@link Builder#build()} validates everything and the object is
 * immutable afterwards. A builder that can produce an invalid object is worse than a constructor,
 * because it hides the missing field until something downstream breaks.
 */
public final class PaymentRequest {

    private static final Pattern MERCHANT_ID = Pattern.compile("[A-Z]{2}-\\d{8}");
    // Precompiled once (post 1): String.matches would compile this regex on every build().
    private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");
    private static final long MAX_AMOUNT_PAISE = 10_000_000_00L; // 1 crore rupees, a business limit

    private final String merchantId;
    // Simplification: the amount is in paise, so the currency is effectively INR. Pairing a long
    // with a separate currency string is a known smell; post 3 replaces both with a Money type.
    private final long amountPaise;
    private final String currency;
    private final PaymentMethod method;
    private final String customerEmail;     // optional
    private final String notes;             // optional
    private final Map<String, String> metadata;
    private final String idempotencyKey;    // optional; post 20 covers why it matters

    private PaymentRequest(Builder b) {
        this.merchantId = b.merchantId;
        this.amountPaise = b.amountPaise;
        this.currency = b.currency;
        this.method = b.method;
        this.customerEmail = b.customerEmail;
        this.notes = b.notes;
        this.metadata = Map.copyOf(b.metadata);   // defensive copy: later builder changes can't leak in
        this.idempotencyKey = b.idempotencyKey;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** A builder pre-filled from this request, for "same as before, but..." changes. */
    public Builder toBuilder() {
        Builder b = new Builder().merchantId(merchantId).amountPaise(amountPaise).currency(currency).method(method);
        b.customerEmail = customerEmail;
        b.notes = notes;
        b.metadata.putAll(metadata);
        b.idempotencyKey = idempotencyKey;
        return b;
    }

    public String merchantId() { return merchantId; }
    public long amountPaise() { return amountPaise; }
    public String currency() { return currency; }
    public PaymentMethod method() { return method; }
    public Optional<String> customerEmail() { return Optional.ofNullable(customerEmail); }
    public Optional<String> notes() { return Optional.ofNullable(notes); }
    public Map<String, String> metadata() { return metadata; }
    public Optional<String> idempotencyKey() { return Optional.ofNullable(idempotencyKey); }

    /**
     * Not thread-safe, and doesn't need to be: a builder lives inside one method.
     * The product it builds is immutable and safe to share.
     */
    public static final class Builder {
        private String merchantId;
        private long amountPaise;
        private boolean amountSet;
        private String currency = "INR";        // a sensible default, stated explicitly
        private PaymentMethod method;
        private String customerEmail;
        private String notes;
        private final Map<String, String> metadata = new LinkedHashMap<>();
        private String idempotencyKey;

        private Builder() { }

        public Builder merchantId(String merchantId) { this.merchantId = merchantId; return this; }
        public Builder amountPaise(long amountPaise) { this.amountPaise = amountPaise; this.amountSet = true; return this; }
        public Builder currency(String currency) { this.currency = currency; return this; }
        public Builder method(PaymentMethod method) { this.method = method; return this; }
        public Builder customerEmail(String email) { this.customerEmail = email; return this; }
        public Builder notes(String notes) { this.notes = notes; return this; }
        public Builder idempotencyKey(String key) { this.idempotencyKey = key; return this; }

        public Builder metadata(String key, String value) {
            if (metadata.size() >= 20 && !metadata.containsKey(key)) {
                throw new IllegalArgumentException("at most 20 metadata entries");
            }
            metadata.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
            return this;
        }

        /** Validates every rule, reports all problems at once, then builds an immutable request. */
        public PaymentRequest build() {
            StringBuilder problems = new StringBuilder();
            if (merchantId == null || !MERCHANT_ID.matcher(merchantId).matches()) {
                problems.append("merchantId must look like MH-12345678; ");
            }
            if (!amountSet) {
                problems.append("amountPaise is required; ");
            } else if (amountPaise <= 0 || amountPaise > MAX_AMOUNT_PAISE) {
                problems.append("amountPaise must be 1 to ").append(MAX_AMOUNT_PAISE).append("; ");
            }
            if (currency == null || !CURRENCY.matcher(currency).matches()) {
                problems.append("currency must be a 3-letter ISO code; ");
            }
            if (method == null) {
                problems.append("method is required; ");
            }
            // A deliberately light check: real email validation belongs to sending a confirmation, not a regex.
            if (customerEmail != null && !customerEmail.contains("@")) {
                problems.append("customerEmail is not an email address; ");
            }
            if (!problems.isEmpty()) {
                throw new IllegalStateException("Invalid payment request: " + problems.toString().trim());
            }
            return new PaymentRequest(this);
        }
    }
}
