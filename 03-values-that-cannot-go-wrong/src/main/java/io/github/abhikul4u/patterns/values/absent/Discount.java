package io.github.abhikul4u.patterns.values.absent;

import io.github.abhikul4u.patterns.values.money.Money;

import java.math.RoundingMode;

/**
 * Null Object: when "nothing" has a correct behavior, model it as an object.
 *
 * <p>Checkout always applies a discount. When the customer has no coupon, the discount is
 * {@link NoDiscount}, which takes off zero. No {@code if (discount != null)} anywhere, and no
 * NullPointerException on the busiest day of the year.
 */
public sealed interface Discount permits Discount.NoDiscount, Discount.PercentOff, Discount.FlatOff {

    /** The amount to take off. Never more than the price. */
    Money amountOff(Money price);

    /** The one shared "nothing" discount. Immutable, so one instance is enough (a flyweight, post 1). */
    NoDiscount NONE = new NoDiscount();

    record NoDiscount() implements Discount {
        public Money amountOff(Money price) { return Money.zero(price.currency()); }
    }

    record PercentOff(int basisPoints) implements Discount {
        public PercentOff {
            if (basisPoints <= 0 || basisPoints > 10_000) {
                throw new IllegalArgumentException("percent off must be 0.01% to 100%");
            }
        }
        public Money amountOff(Money price) { return price.percent(basisPoints, RoundingMode.HALF_UP); }
    }

    record FlatOff(Money amount) implements Discount {
        public Money amountOff(Money price) {
            return amount.compareTo(price) > 0 ? price : amount;   // never take off more than the price
        }
    }
}
