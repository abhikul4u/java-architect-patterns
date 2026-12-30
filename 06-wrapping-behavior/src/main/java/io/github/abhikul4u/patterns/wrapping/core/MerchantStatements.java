package io.github.abhikul4u.patterns.wrapping.core;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.time.YearMonth;

/**
 * The service every wrapper in this module wraps. Callers only ever see this interface, which is
 * what lets us add timing, caching, access checks, validation and logging without touching the
 * implementation or the callers.
 *
 * <p>The constraints are part of the contract. A validation interceptor checks them before the
 * call reaches the implementation; in Spring, {@code @Validated} on the bean does the same.
 */
public interface MerchantStatements {

    Statement monthly(@Sensitive @NotNull @Pattern(regexp = "M[0-9]{6}") String merchantId,
                      @NotNull YearMonth month);

    /**
     * A quarter is three monthly statements added up. Note that this default method calls
     * {@link #monthly} on {@code this}: through a JDK dynamic proxy, {@code this} is the proxy,
     * so each of those three calls is intercepted too. Compare with Spring's class-based
     * self-invocation in {@code selfcall.QuarterlyReport}, where it is not.
     */
    default Statement quarter(String merchantId, YearMonth firstMonth) {
        long paise = 0;
        int payments = 0;
        for (int i = 0; i < 3; i++) {
            Statement s = monthly(merchantId, firstMonth.plusMonths(i));
            paise += s.settledPaise();
            payments += s.payments();
        }
        return new Statement(merchantId, firstMonth, paise, payments);
    }
}
