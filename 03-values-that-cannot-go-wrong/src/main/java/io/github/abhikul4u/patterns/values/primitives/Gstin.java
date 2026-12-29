package io.github.abhikul4u.patterns.values.primitives;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * An Indian GST identification number: 15 characters, starting with a two-digit state code and
 * containing the holder's PAN.
 *
 * <p>Only the format is checked here. The last character is a check digit, and production code
 * should verify it too, or call the GST network's verification service.
 */
public record Gstin(String value) {

    private static final Pattern FORMAT = Pattern.compile("\\d{2}[A-Z]{5}\\d{4}[A-Z][1-9A-Z]Z[0-9A-Z]");

    public Gstin {
        Objects.requireNonNull(value, "gstin");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("not a GSTIN: " + value);
        }
    }

    /** The two-digit state code, for example 27 for Maharashtra. */
    public String stateCode() {
        return value.substring(0, 2);
    }
}
