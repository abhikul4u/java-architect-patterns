package io.github.abhikul4u.patterns.wrapping.decorate;

import io.github.abhikul4u.patterns.wrapping.core.MerchantStatements;
import io.github.abhikul4u.patterns.wrapping.core.Statement;

import java.time.Clock;
import java.time.YearMonth;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Caching proxy: answers repeat questions without asking the database.
 *
 * <p>The business rule decides what may be cached, not the technology. A closed month never
 * changes, so it can be cached forever. The current month changes with every payment, so it is
 * never cached. A cache that ignores this shows a merchant yesterday's numbers.
 *
 * <p>The key includes the merchant. Where this sits in the chain matters even more: it must sit
 * inside the access check, never outside it (see {@code WrapperOrderTest}).
 */
public final class CachingStatements implements MerchantStatements {

    private record Key(String merchantId, YearMonth month) {
    }

    private final MerchantStatements inner;
    private final Clock clock;
    private final ConcurrentHashMap<Key, Statement> closedMonths = new ConcurrentHashMap<>();

    public CachingStatements(MerchantStatements inner, Clock clock) {
        this.inner = inner;
        this.clock = clock;
    }

    @Override
    public Statement monthly(String merchantId, YearMonth month) {
        if (!month.isBefore(YearMonth.now(clock))) {
            return inner.monthly(merchantId, month);        // still open: always fresh
        }
        // computeIfAbsent runs the query once per key even when many threads ask at once.
        return closedMonths.computeIfAbsent(new Key(merchantId, month), k -> inner.monthly(k.merchantId(), k.month()));
    }

    public int size() {
        return closedMonths.size();
    }
}
