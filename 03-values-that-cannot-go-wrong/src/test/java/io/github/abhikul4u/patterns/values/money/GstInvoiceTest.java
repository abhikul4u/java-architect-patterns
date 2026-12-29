package io.github.abhikul4u.patterns.values.money;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GstInvoiceTest {

    @Test
    void roundingEachHalfSeparatelyLosesAPaisa() {
        Money taxable = Money.of("10.05", "INR");
        GstInvoice naive = GstInvoice.naive(taxable, 1_800);
        GstInvoice careful = GstInvoice.careful(taxable, 1_800);
        // 18% of 10.05 is 1.809, so the tax is 1.81. Two separate 9% roundings give 0.90 + 0.90.
        assertThat(naive.totalTax()).isEqualTo(Money.of("1.80", "INR"));
        assertThat(careful.totalTax()).isEqualTo(Money.of("1.81", "INR"));
        assertThat(careful.cgst()).isEqualTo(Money.of("0.91", "INR"));
        assertThat(careful.sgst()).isEqualTo(Money.of("0.90", "INR"));
    }

    @Test
    void carefulInvoiceAlwaysAddsUp() {
        for (long paise = 1; paise <= 100_000; paise += 7) {
            Money taxable = Money.ofMinor(paise, "INR");
            GstInvoice invoice = GstInvoice.careful(taxable, 1_800);
            assertThat(invoice.cgst().plus(invoice.sgst())).isEqualTo(invoice.totalTax());
            assertThat(invoice.totalTax()).isEqualTo(taxable.percent(1_800, java.math.RoundingMode.HALF_UP));
        }
    }
}
