package io.github.abhikul4u.patterns.values.primitives;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A UPI ID (virtual payment address) such as {@code asha.k@okbank}.
 *
 * <p>Normalized once, at creation: trimmed and lower-cased, so {@code Asha.K@OKBANK} and
 * {@code asha.k@okbank} are the same value, compare equal and hash the same. The format check is
 * deliberately simple; the real test of a UPI ID is the bank's verification call.
 */
public record UpiId(String value) {

    private static final Pattern FORMAT = Pattern.compile("[a-z0-9._-]{2,256}@[a-z]{2,64}");

    public UpiId {
        Objects.requireNonNull(value, "upi id");
        value = value.strip().toLowerCase(Locale.ROOT);
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("not a UPI ID: " + value);
        }
    }

    /** The handle after the @, which identifies the payment app or bank. */
    public String handle() {
        return value.substring(value.indexOf('@') + 1);
    }
}
