package io.github.abhikul4u.patterns.values.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Money: an amount and its currency, kept together and checked together.
 *
 * <p>Design choices, each a lesson:
 * <ul>
 *   <li>The amount is stored as a {@code long} count of the currency's minor unit (paise for INR,
 *       cents for USD, none for JPY, fils for KWD). Exact, fast, and no scale surprises.</li>
 *   <li>Immutable record: every operation returns a new value, so a {@code Money} can be shared
 *       across threads and used as a map key safely.</li>
 *   <li>Operations across currencies fail loudly. Adding rupees to dollars is a bug, not a sum.</li>
 *   <li>No silent rounding at the door: {@code of("10.005", "INR")} is rejected, because INR has two
 *       decimal places. Rounding happens only where the business decides, with an explicit mode.</li>
 *   <li>Arithmetic uses {@code Math.addExact} and friends, so overflow throws instead of wrapping.</li>
 * </ul>
 */
public record Money(long minorUnits, Currency currency) implements Comparable<Money> {

    public Money {
        Objects.requireNonNull(currency, "currency");
        if (currency.getDefaultFractionDigits() < 0) {
            throw new IllegalArgumentException(currency + " has no minor unit and is not supported");
        }
    }

    // ---- creation -------------------------------------------------------------------------

    /** From a decimal string such as "499.00". Never from a double. */
    public static Money of(String amount, String currencyCode) {
        Currency currency = Currency.getInstance(currencyCode);
        BigDecimal value = new BigDecimal(amount);
        int digits = currency.getDefaultFractionDigits();
        if (value.stripTrailingZeros().scale() > digits) {
            throw new IllegalArgumentException(
                    amount + " has more decimal places than " + currencyCode + " allows (" + digits + ")");
        }
        return new Money(value.movePointRight(digits).longValueExact(), currency);
    }

    public static Money ofMinor(long minorUnits, String currencyCode) {
        return new Money(minorUnits, Currency.getInstance(currencyCode));
    }

    public static Money zero(Currency currency) {
        return new Money(0, currency);
    }

    // ---- arithmetic -----------------------------------------------------------------------

    public Money plus(Money other) {
        requireSameCurrency(other);
        return new Money(Math.addExact(minorUnits, other.minorUnits), currency);
    }

    public Money minus(Money other) {
        requireSameCurrency(other);
        return new Money(Math.subtractExact(minorUnits, other.minorUnits), currency);
    }

    public Money negate() {
        return new Money(Math.negateExact(minorUnits), currency);
    }

    /**
     * A percentage in basis points (1800 = 18%), rounded with the mode the business chose.
     * HALF_EVEN ("banker's rounding") avoids a systematic upward drift over millions of rows;
     * HALF_UP matches what most people expect on a single receipt. Make the choice explicit.
     */
    public Money percent(int basisPoints, RoundingMode mode) {
        BigDecimal result = BigDecimal.valueOf(minorUnits)
                .multiply(BigDecimal.valueOf(basisPoints))
                .divide(BigDecimal.valueOf(10_000), 0, mode);
        return new Money(result.longValueExact(), currency);
    }

    /**
     * Splits this amount in the given ratios without losing or inventing a single minor unit.
     * The remainder goes one unit at a time to the first parts. ₹100 in three equal parts gives
     * 33.34, 33.33 and 33.33; the parts always add up to the whole.
     *
     * <p>Giving leftovers to the first parts is simple and predictable, so put the party that should
     * absorb rounding first (for example the platform, not the merchant). If fairness by size of
     * remainder matters, use the largest-remainder method instead; the sum is exact either way.
     */
    public List<Money> allocate(int... ratios) {
        if (ratios.length == 0) {
            throw new IllegalArgumentException("at least one ratio");
        }
        long total = 0;
        for (int r : ratios) {
            if (r < 0) {
                throw new IllegalArgumentException("ratios must not be negative");
            }
            total += r;
        }
        if (total == 0) {
            throw new IllegalArgumentException("ratios must not all be zero");
        }
        long[] parts = new long[ratios.length];
        long allocated = 0;
        for (int i = 0; i < ratios.length; i++) {
            parts[i] = Math.multiplyExact(minorUnits, ratios[i]) / total;   // rounds toward zero
            allocated += parts[i];
        }
        long remainder = minorUnits - allocated;
        long step = Long.signum(remainder);
        for (int i = 0; remainder != 0; i = (i + 1) % parts.length) {
            if (ratios[i] > 0) {
                parts[i] += step;
                remainder -= step;
            }
        }
        List<Money> result = new ArrayList<>(parts.length);
        for (long p : parts) {
            result.add(new Money(p, currency));
        }
        return Collections.unmodifiableList(result);
    }

    // ---- queries and presentation -----------------------------------------------------------

    public boolean isZero() { return minorUnits == 0; }

    public boolean isNegative() { return minorUnits < 0; }

    public BigDecimal toBigDecimal() {
        return BigDecimal.valueOf(minorUnits, currency.getDefaultFractionDigits());
    }

    /** Formatting is presentation: the same value shows as ₹1,00,000.00 in India and differently elsewhere. */
    public String format(Locale locale) {
        NumberFormat format = NumberFormat.getCurrencyInstance(locale);
        format.setCurrency(currency);
        format.setMinimumFractionDigits(currency.getDefaultFractionDigits());
        format.setMaximumFractionDigits(currency.getDefaultFractionDigits());
        return format.format(toBigDecimal());
    }

    /**
     * Indian digit grouping (lakh and crore): ₹1,00,000.00 and ₹1,00,00,000.00.
     *
     * <p>Why this exists: {@code java.text.DecimalFormat} supports only one grouping size, so the
     * JDK formats one lakh as 100,000 even for the en-IN locale. Browsers ({@code Intl.NumberFormat})
     * and ICU4J do support Indian grouping. In a Java backend, either format in the UI layer, use
     * ICU4J, or group explicitly as here.
     */
    public String formatIndian() {
        BigDecimal value = toBigDecimal();
        String plain = value.abs().toPlainString();
        int dot = plain.indexOf('.');
        String whole = dot < 0 ? plain : plain.substring(0, dot);
        String fraction = dot < 0 ? "" : plain.substring(dot);
        StringBuilder grouped = new StringBuilder();
        int len = whole.length();
        if (len <= 3) {
            grouped.append(whole);
        } else {
            String head = whole.substring(0, len - 3);
            String last3 = whole.substring(len - 3);
            int first = head.length() % 2;
            if (first > 0) {
                grouped.append(head, 0, first);
            }
            for (int i = first; i < head.length(); i += 2) {
                if (!grouped.isEmpty()) {
                    grouped.append(',');
                }
                grouped.append(head, i, i + 2);
            }
            grouped.append(',').append(last3);
        }
        return (value.signum() < 0 ? "-" : "") + currency.getSymbol(Locale.forLanguageTag("en-IN")) + grouped + fraction;
    }

    @Override
    public int compareTo(Money other) {
        requireSameCurrency(other);
        return Long.compare(minorUnits, other.minorUnits);
    }

    /** Readable in logs: "INR 499.00". Never use toString for customer-facing text; use format(). */
    @Override
    public String toString() {
        return currency.getCurrencyCode() + " " + toBigDecimal().toPlainString();
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "other");
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException("Currency mismatch: " + currency + " vs " + other.currency);
        }
    }
}
