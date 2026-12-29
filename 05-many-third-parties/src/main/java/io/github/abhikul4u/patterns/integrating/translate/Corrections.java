package io.github.abhikul4u.patterns.integrating.translate;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Data corrections: small, deterministic clean-ups applied during translation.
 *
 * <p>The rules for what may be corrected:
 * <ul>
 *   <li>Only formatting we can fix with certainty: whitespace and letter case. Not even a
 *       "helpful" prefix strip: a real tracking number may start with the same letters.</li>
 *   <li>Only known partner defects, written down with the partner (see {@link #epochMillis}).</li>
 *   <li>Never a business value. We don't guess a status, an amount or a date that doesn't exist;
 *       those fail validation and go to a person.</li>
 *   <li>The raw message is kept in the inbox, so every correction can be audited and replayed.</li>
 * </ul>
 * In production, count each correction as a metric per partner: a rising count is the first sign
 * that a partner changed something.
 */
public final class Corrections {

    private static final Pattern SPACES = Pattern.compile("\\s+");
    /** Year 5138 in seconds, but only 1973 in milliseconds: no genuine millisecond value is this small. */
    private static final long SMALLEST_PLAUSIBLE_MILLIS = 100_000_000_000L;

    private Corrections() {
    }

    /** " wb 5551 2345 " becomes "WB55512345": labels print numbers in groups, and people copy them. */
    public static String trackingId(String raw) {
        return SPACES.matcher(raw).replaceAll("").toUpperCase(Locale.ROOT);
    }

    /** "  Pune   Hub " becomes "Pune Hub". */
    public static String location(String raw) {
        return raw == null ? "" : SPACES.matcher(raw.strip()).replaceAll(" ");
    }

    /**
     * Courier A's documented defect: some of its hubs send epoch seconds in a milliseconds field.
     * A value too small to be milliseconds is read as seconds. Without this, those events would say
     * January 1970, fail validation and wait in the parking lot.
     */
    public static long epochMillis(long value) {
        return value < SMALLEST_PLAUSIBLE_MILLIS ? value * 1000 : value;
    }
}
