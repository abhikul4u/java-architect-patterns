package io.github.abhikul4u.patterns.passing.chain;

import java.util.Map;
import java.util.Optional;

/** Declines a payment above the limit for its merchant category. Unknown categories get the default. */
public final class AmountLimitCheck implements RiskCheck {

    private final Map<String, Long> limitByCategory;
    private final long defaultLimitPaise;

    public AmountLimitCheck(Map<String, Long> limitByCategory, long defaultLimitPaise) {
        if (defaultLimitPaise <= 0) throw new IllegalArgumentException("default limit must be positive");
        limitByCategory.forEach((category, limit) -> {
            if (limit == null || limit <= 0) throw new IllegalArgumentException("limit must be positive: " + category);
        });
        this.limitByCategory = Map.copyOf(limitByCategory);
        this.defaultLimitPaise = defaultLimitPaise;
    }

    @Override public String name() { return "amount-limit"; }

    @Override
    public Optional<Decision.Stop> check(PaymentRequest payment) {
        long limit = limitByCategory.getOrDefault(payment.merchantCategory(), defaultLimitPaise);
        return payment.amountPaise() > limit
                ? Optional.of(new Decision.Decline("amount over category limit"))
                : Optional.empty();
    }
}
