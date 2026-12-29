package io.github.abhikul4u.patterns.sharing.singleton;

import java.util.Currency;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lazy singleton with the initialization-on-demand holder idiom.
 *
 * <p>Business need: the catalog of currencies the platform settles in is read on every payment,
 * but building it is not free, and many processes (batch jobs, tests) never need it.
 *
 * <p>How it works: the JVM initializes the nested {@code Holder} class only when
 * {@link #instance()} first touches it, and class initialization is guaranteed to run once,
 * under a lock the JVM manages (Java Language Specification, section 12.4.2).
 * So we get laziness and thread safety with no {@code synchronized} and no {@code volatile}.
 */
public final class CurrencyCatalog {

    /** The currencies this platform settles in. In a real system this comes from configuration. */
    private static final Set<String> SETTLEMENT_CODES = Set.of("INR", "USD", "EUR", "GBP", "AED", "SGD");

    private final Map<String, Currency> byCode;

    private CurrencyCatalog() {
        // Runs exactly once, the first time instance() is called.
        this.byCode = SETTLEMENT_CODES.stream()
                .map(Currency::getInstance)
                .collect(Collectors.toUnmodifiableMap(Currency::getCurrencyCode, Function.identity()));
    }

    /** The JVM loads this class, and creates the instance, on first use only. */
    private static final class Holder {
        private static final CurrencyCatalog INSTANCE = new CurrencyCatalog();
    }

    public static CurrencyCatalog instance() {
        return Holder.INSTANCE;
    }

    /** @return true if the platform can settle in this ISO 4217 currency code */
    public boolean supports(String code) {
        return byCode.containsKey(code);
    }

    /** @return the currency, or throws if the platform does not settle in it */
    public Currency require(String code) {
        Currency currency = byCode.get(code);
        if (currency == null) {
            throw new IllegalArgumentException("Unsupported settlement currency: " + code);
        }
        return currency;
    }
}
