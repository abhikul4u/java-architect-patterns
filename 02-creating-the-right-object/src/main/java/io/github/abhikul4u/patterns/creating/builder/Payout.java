package io.github.abhikul4u.patterns.creating.builder;

import java.util.Objects;

/**
 * Step builder: the compiler enforces the order of required fields, so a payout without a
 * beneficiary or an amount cannot even be written. Worth it for objects that are created in many
 * places by many teams; overkill for most.
 *
 * <pre>{@code
 * Payout p = Payout.toMerchant("MH-12345678").amountPaise(1_500_00).viaNeft().build();
 * }</pre>
 */
public final class Payout {

    public enum Rail { NEFT, IMPS, RTGS }

    private final String merchantId;
    private final long amountPaise;
    private final Rail rail;
    private final String reference;

    private Payout(String merchantId, long amountPaise, Rail rail, String reference) {
        this.merchantId = merchantId;
        this.amountPaise = amountPaise;
        this.rail = rail;
        this.reference = reference;
    }

    public static AmountStep toMerchant(String merchantId) {
        Objects.requireNonNull(merchantId, "merchantId");
        return amount -> new RailStep() {
            public OptionalStep viaNeft() { return new OptionalStep(merchantId, amount, Rail.NEFT); }
            public OptionalStep viaImps() { return new OptionalStep(merchantId, amount, Rail.IMPS); }
            public OptionalStep viaRtgs() { return new OptionalStep(merchantId, amount, Rail.RTGS); }
        };
    }

    public interface AmountStep { RailStep amountPaise(long amountPaise); }

    public interface RailStep { OptionalStep viaNeft(); OptionalStep viaImps(); OptionalStep viaRtgs(); }

    /** The last step: optional fields, then build. */
    public static final class OptionalStep {
        private final String merchantId;
        private final long amountPaise;
        private final Rail rail;
        private String reference;

        private OptionalStep(String merchantId, long amountPaise, Rail rail) {
            this.merchantId = merchantId;
            this.amountPaise = amountPaise;
            this.rail = rail;
        }

        public OptionalStep reference(String reference) { this.reference = reference; return this; }

        public Payout build() {
            if (amountPaise <= 0) {
                throw new IllegalStateException("payout amount must be positive");
            }
            // RTGS in India is for large-value transfers; a minimum of 2 lakh rupees applies.
            if (rail == Rail.RTGS && amountPaise < 2_00_000_00L) {
                throw new IllegalStateException("RTGS needs at least 2,00,000 rupees");
            }
            return new Payout(merchantId, amountPaise, rail, reference);
        }
    }

    public String merchantId() { return merchantId; }
    public long amountPaise() { return amountPaise; }
    public Rail rail() { return rail; }
    public String reference() { return reference; }
}
