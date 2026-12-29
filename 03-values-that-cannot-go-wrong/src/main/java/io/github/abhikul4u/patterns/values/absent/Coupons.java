package io.github.abhikul4u.patterns.values.absent;

import io.github.abhikul4u.patterns.values.money.Money;

import java.util.Map;
import java.util.Optional;

/**
 * Two ways to say "not found", for two different questions.
 *
 * <ul>
 *   <li>{@link #find}: returns {@code Optional}, because the caller needs to know the coupon is
 *       missing, for example to show "invalid coupon code".</li>
 *   <li>{@link #discountFor}: returns a Null Object, because at the price calculation the right
 *       behavior for "no valid coupon" is simply "no discount".</li>
 * </ul>
 */
public final class Coupons {

    private final Map<String, Discount> byCode = Map.of(
            "DIWALI10", new Discount.PercentOff(1_000),
            "FLAT100", new Discount.FlatOff(Money.of("100.00", "INR")));

    /** Optional as a return type: absence is part of the answer. */
    public Optional<Discount> find(String code) {
        return Optional.ofNullable(code).map(String::strip).map(byCode::get);
    }

    /** Null Object: absence has a safe default behavior. */
    public Discount discountFor(String code) {
        return find(code).orElse(Discount.NONE);
    }
}
