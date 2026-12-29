package io.github.abhikul4u.patterns.sharing.flyweight;

import java.util.regex.Pattern;

/**
 * The flyweight hiding in plain sight: a compiled regular expression.
 *
 * <p>{@code String.matches(regex)} compiles the regex every time it is called. In a validator
 * that runs on every request, that is thousands of identical {@link Pattern} objects per second.
 * A compiled {@link Pattern} is immutable and thread-safe, so one shared instance serves every
 * thread. (A {@link java.util.regex.Matcher} is not thread-safe: create one per use, as below.)
 *
 * <p>The benchmarks module measures the difference instead of claiming it.
 */
public final class MerchantValidator {

    /** Example merchant id format: two letters, a hyphen, eight digits. Compiled once, shared forever. */
    private static final Pattern MERCHANT_ID = Pattern.compile("[A-Z]{2}-\\d{8}");

    private MerchantValidator() {
    }

    /** The common, slow way: compiles the pattern on every call. Kept here only for comparison. */
    public static boolean isValidSlow(String merchantId) {
        return merchantId != null && merchantId.matches("[A-Z]{2}-\\d{8}");
    }

    /** The shared-pattern way: compile once, create a cheap Matcher per call. */
    public static boolean isValid(String merchantId) {
        return merchantId != null && MERCHANT_ID.matcher(merchantId).matches();
    }
}
