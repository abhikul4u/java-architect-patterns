package io.github.abhikul4u.patterns.wrapping.core;

import java.time.YearMonth;

/**
 * A merchant's settlement statement for one month: what we paid them, and for how many payments.
 * Amounts in paise, as in post 3.
 */
public record Statement(String merchantId, YearMonth month, long settledPaise, int payments) {
}
