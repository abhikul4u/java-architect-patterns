package io.github.abhikul4u.patterns.values.primitives;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A domain primitive: a tiny value object that replaces a bare {@code String}.
 *
 * <p>Once a method takes {@code MerchantId} instead of {@code String}, nobody can pass a customer
 * email or an order id by mistake, and every {@code MerchantId} in the system is known to be valid,
 * because the only way to get one is through this constructor.
 */
public record MerchantId(String value) {

    private static final Pattern FORMAT = Pattern.compile("[A-Z]{2}-\\d{8}");

    public MerchantId {
        Objects.requireNonNull(value, "merchant id");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("merchant id must look like MH-12345678");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
