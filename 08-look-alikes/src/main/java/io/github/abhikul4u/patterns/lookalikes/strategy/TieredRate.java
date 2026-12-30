package io.github.abhikul4u.patterns.lookalikes.strategy;

import java.util.List;
import java.util.Objects;

/**
 * Volume slabs: the more a merchant has processed this month, the lower the rate. The slab is
 * chosen by the volume before this payment, so the order of payments within a month decides which
 * rate each one gets, and that order must be the one the ledger records.
 */
public record TieredRate(String id, int version, List<Tier> tiers) implements PricingPlan {

    /** From this month-to-date volume (inclusive) upward, charge this rate. */
    public record Tier(long fromPaise, int basisPoints) {
    }

    public TieredRate {
        Objects.requireNonNull(id, "id");
        if (version < 1) {
            throw new IllegalArgumentException(id + ": version must be 1 or more");
        }
        tiers = List.copyOf(tiers);
        if (tiers.isEmpty() || tiers.getFirst().fromPaise() != 0) {
            throw new IllegalArgumentException(id + ": the first tier must start at 0");
        }
        for (int i = 0; i < tiers.size(); i++) {
            BasisPoints.check(tiers.get(i).basisPoints(), id + " tier " + i);
            if (i > 0 && tiers.get(i).fromPaise() <= tiers.get(i - 1).fromPaise()) {
                throw new IllegalArgumentException(id + ": tiers must start at strictly increasing volumes");
            }
        }
    }

    @Override
    public Fee fee(Payment payment, long monthToDatePaise) {
        if (monthToDatePaise < 0) {
            throw new IllegalArgumentException("month-to-date volume can't be negative");
        }
        Tier tier = tiers.getFirst();
        for (Tier t : tiers) {
            if (monthToDatePaise >= t.fromPaise()) {
                tier = t;
            }
        }
        return new Fee(BasisPoints.of(payment.amountPaise(), tier.basisPoints()), id, version,
                "tier from " + tier.fromPaise() + " paise at " + tier.basisPoints() + " bp");
    }
}
