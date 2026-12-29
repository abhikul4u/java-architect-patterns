package io.github.abhikul4u.patterns.values.money;

import java.math.RoundingMode;
import java.util.List;

/**
 * A worked example of why money needs care: GST on an intra-state sale is split equally into
 * central (CGST) and state (SGST) tax.
 *
 * <p>The naive way computes 9% and 9% separately and rounds each. The careful way computes the
 * total tax once, rounds once, then allocates it into two halves. On some amounts the two ways
 * differ by a paisa, and then the invoice lines don't add up to the total the customer paid.
 * Rates and rounding here are simplified for teaching; follow your tax adviser for real invoices.
 */
public record GstInvoice(Money taxable, Money cgst, Money sgst) {

    /** Naive: two separate roundings. */
    public static GstInvoice naive(Money taxable, int totalRateBasisPoints) {
        Money cgst = taxable.percent(totalRateBasisPoints / 2, RoundingMode.HALF_UP);
        Money sgst = taxable.percent(totalRateBasisPoints / 2, RoundingMode.HALF_UP);
        return new GstInvoice(taxable, cgst, sgst);
    }

    /** Careful: round the total once, then split it so the halves always add up. */
    public static GstInvoice careful(Money taxable, int totalRateBasisPoints) {
        Money totalTax = taxable.percent(totalRateBasisPoints, RoundingMode.HALF_UP);
        List<Money> halves = totalTax.allocate(1, 1);
        return new GstInvoice(taxable, halves.get(0), halves.get(1));
    }

    public Money totalTax() {
        return cgst.plus(sgst);
    }

    public Money grandTotal() {
        return taxable.plus(totalTax());
    }
}
