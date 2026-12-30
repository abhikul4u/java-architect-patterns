package io.github.abhikul4u.patterns.lookalikes.strategy;

import java.util.Objects;

/** The same percentage on every payment. */
public record FlatRate(String id, int version, int basisPoints) implements PricingPlan {

    public FlatRate {
        Objects.requireNonNull(id, "id");
        if (version < 1) {
            throw new IllegalArgumentException(id + ": version must be 1 or more");
        }
        BasisPoints.check(basisPoints, id);
    }

    @Override
    public Fee fee(Payment payment, long monthToDatePaise) {
        return new Fee(BasisPoints.of(payment.amountPaise(), basisPoints), id, version, "flat " + basisPoints + " bp");
    }
}
