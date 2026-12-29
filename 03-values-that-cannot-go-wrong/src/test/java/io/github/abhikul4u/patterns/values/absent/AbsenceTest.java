package io.github.abhikul4u.patterns.values.absent;

import io.github.abhikul4u.patterns.values.money.Money;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AbsenceTest {

    private final Coupons coupons = new Coupons();
    private final Money price = Money.of("499.00", "INR");

    @Test
    void optionalTellsTheCallerTheCouponIsMissing() {
        assertThat(coupons.find("NOPE")).isEmpty();
        assertThat(coupons.find(null)).isEmpty();
        assertThat(coupons.find(" DIWALI10 ")).isPresent();
    }

    @Test
    void nullObjectMakesNoCouponJustNoDiscount() {
        Discount none = coupons.discountFor("NOPE");
        assertThat(none).isSameAs(Discount.NONE);
        assertThat(none.amountOff(price)).isEqualTo(Money.of("0.00", "INR"));
    }

    @Test
    void realDiscountsWork() {
        assertThat(coupons.discountFor("DIWALI10").amountOff(price)).isEqualTo(Money.of("49.90", "INR"));
        assertThat(coupons.discountFor("FLAT100").amountOff(Money.of("60.00", "INR")))
                .isEqualTo(Money.of("60.00", "INR"));   // never more than the price
    }
}
