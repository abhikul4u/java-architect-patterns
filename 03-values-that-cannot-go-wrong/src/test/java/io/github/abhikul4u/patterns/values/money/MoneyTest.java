package io.github.abhikul4u.patterns.values.money;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    private static Money inr(String amount) { return Money.of(amount, "INR"); }

    @Test
    void equalValuesAreEqualWhateverTheyWereWrittenAs() {
        assertThat(inr("10.0")).isEqualTo(inr("10.00")).hasSameHashCodeAs(inr("10"));
        Set<Money> set = new HashSet<>(List.of(inr("10.0"), inr("10.00")));
        assertThat(set).hasSize(1);
    }

    @Test
    void bigDecimalEqualsIsScaleSensitiveWhichIsWhyMoneyAvoidsIt() {
        assertThat(new BigDecimal("10.0")).isNotEqualTo(new BigDecimal("10.00"));
        assertThat(new BigDecimal("10.0").compareTo(new BigDecimal("10.00"))).isZero();
    }

    @Test
    void doubleCannotRepresentMoney() {
        assertThat(0.1 + 0.2).isNotEqualTo(0.3);
        assertThat(inr("0.10").plus(inr("0.20"))).isEqualTo(inr("0.30"));
    }

    @Test
    void neverRoundsSilentlyAtTheDoor() {
        assertThatThrownBy(() -> inr("10.005")).hasMessageContaining("decimal places");
        assertThat(Money.of("1500", "JPY").minorUnits()).isEqualTo(1500);      // no minor unit
        assertThat(Money.of("1.250", "KWD").minorUnits()).isEqualTo(1250);     // three decimals
    }

    @Test
    void currenciesNeverMix() {
        assertThatThrownBy(() -> inr("10.00").plus(Money.of("10.00", "USD")))
                .hasMessageContaining("Currency mismatch");
    }

    @Test
    void overflowThrowsInsteadOfWrapping() {
        Money huge = Money.ofMinor(Long.MAX_VALUE, "INR");
        assertThatThrownBy(() -> huge.plus(Money.ofMinor(1, "INR"))).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void allocationNeverLosesOrInventsAPaisa() {
        assertThat(inr("100.00").allocate(1, 1, 1)).containsExactly(inr("33.34"), inr("33.33"), inr("33.33"));
        assertThat(inr("-100.00").allocate(1, 1, 1)).containsExactly(inr("-33.34"), inr("-33.33"), inr("-33.33"));
        List<Money> split = inr("1000.01").allocate(70, 20, 10);   // merchant, platform, partner
        assertThat(split.stream().reduce(Money::plus).orElseThrow()).isEqualTo(inr("1000.01"));
        assertThat(inr("5.00").allocate(0, 1)).containsExactly(inr("0.00"), inr("5.00"));
    }

    @Test
    void roundingModeIsAnExplicitBusinessChoice() {
        Money fivePaise = inr("0.05");
        assertThat(fivePaise.percent(5_000, RoundingMode.HALF_UP)).isEqualTo(inr("0.03"));
        assertThat(fivePaise.percent(5_000, RoundingMode.HALF_EVEN)).isEqualTo(inr("0.02"));
    }

    @Test
    void theJdkCannotFormatIndianGroupingSoMoneyDoesItExplicitly() {
        Money lakh = inr("100000.00");
        // DecimalFormat supports a single grouping size, so even en-IN gives 100,000.00.
        assertThat(lakh.format(Locale.forLanguageTag("en-IN"))).contains("100,000.00");
        assertThat(lakh.formatIndian()).isEqualTo("\u20b91,00,000.00");
        assertThat(inr("10000000.00").formatIndian()).isEqualTo("\u20b91,00,00,000.00");
        assertThat(inr("-1234567.89").formatIndian()).isEqualTo("-\u20b912,34,567.89");
        assertThat(inr("999.00").formatIndian()).isEqualTo("\u20b9999.00");
    }

    @Test
    void toStringIsForLogsAndKeepsTheCurrency() {
        assertThat(inr("499.00")).hasToString("INR 499.00");
    }
}
