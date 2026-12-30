package io.github.abhikul4u.patterns.wrapping.decorate;

import io.github.abhikul4u.patterns.wrapping.core.AccessDeniedException;
import io.github.abhikul4u.patterns.wrapping.core.Caller;
import io.github.abhikul4u.patterns.wrapping.core.CurrentCaller;
import io.github.abhikul4u.patterns.wrapping.core.MerchantStatements;
import io.github.abhikul4u.patterns.wrapping.core.Statement;

import java.time.YearMonth;

/**
 * Protection proxy: a merchant may read only its own statements; finance staff may read all.
 *
 * <p>It fails closed. No caller in the context means no access, never "probably an internal job".
 * Internal jobs run as an explicit caller, so the audit trail always says who asked.
 */
public final class AuthorizingStatements implements MerchantStatements {

    private final MerchantStatements inner;

    public AuthorizingStatements(MerchantStatements inner) {
        this.inner = inner;
    }

    @Override
    public Statement monthly(String merchantId, YearMonth month) {
        Caller caller = CurrentCaller.get().orElseThrow(() -> new AccessDeniedException("no caller"));
        if (!caller.mayRead(merchantId)) {
            throw new AccessDeniedException("not allowed");   // same message whether the merchant exists or not
        }
        return inner.monthly(merchantId, month);
    }
}
