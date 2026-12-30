package io.github.abhikul4u.patterns.wrapping.decorate;

import io.github.abhikul4u.patterns.wrapping.core.MerchantStatements;
import io.github.abhikul4u.patterns.wrapping.core.Statement;

import java.time.Clock;
import java.time.YearMonth;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Caching proxy: answers repeat questions without asking the database.
 *
 * <p>The business rule decides what may be cached, not the technology. A closed month never
 * changes, so it can be cached. The current month changes with every payment, so it is never
 * cached. A cache that ignores this shows a merchant yesterday's numbers. "Current month" is
 * decided in the clock's time zone, so give it the business's zone (Asia/Kolkata for us), not the
 * server's: at 00:30 IST on 1 December, a UTC server still thinks it is November.
 *
 * <p>Two production details:
 * <ul>
 *   <li>One query per key, with no lock held during it. We store a future per key: the first
 *       caller runs the query, everyone else asking for the same month waits on that future.
 *       {@code computeIfAbsent} would also query once, but it runs the query while holding a lock
 *       inside the map, which blocks other keys in the same bin and, on Java 21, pins the carrier
 *       of a virtual thread for the whole database call.</li>
 *   <li>Failures are not cached: a failed query is removed, so the next caller tries again.</li>
 * </ul>
 * This map is unbounded, which is fine for a demo. In production, use a cache library with a size
 * limit (Caffeine's {@code maximumSize}, for example): merchants times months only ever grows.
 *
 * <p>Where this sits in the chain matters even more: inside the access check, never outside it
 * (see {@code WrapperOrderTest}).
 */
public final class CachingStatements implements MerchantStatements {

    private record Key(String merchantId, YearMonth month) {
    }

    private final MerchantStatements inner;
    private final Clock clock;
    private final ConcurrentHashMap<Key, CompletableFuture<Statement>> closedMonths = new ConcurrentHashMap<>();

    public CachingStatements(MerchantStatements inner, Clock clock) {
        this.inner = inner;
        this.clock = clock;
    }

    @Override
    public Statement monthly(String merchantId, YearMonth month) {
        if (!month.isBefore(YearMonth.now(clock))) {
            return inner.monthly(merchantId, month);        // still open: always fresh
        }
        Key key = new Key(merchantId, month);
        CompletableFuture<Statement> mine = new CompletableFuture<>();
        CompletableFuture<Statement> existing = closedMonths.putIfAbsent(key, mine);
        if (existing != null) {
            return await(existing);                         // someone else is querying, or already has
        }
        try {
            Statement s = inner.monthly(merchantId, month); // no lock held while the database works
            mine.complete(s);
            return s;
        } catch (RuntimeException | Error e) {
            closedMonths.remove(key, mine);                 // don't cache a failure
            mine.completeExceptionally(e);
            throw e;
        }
    }

    public int size() {
        return closedMonths.size();
    }

    private static Statement await(CompletableFuture<Statement> f) {
        try {
            return f.join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException r) {
                throw r;                                    // the waiting callers see the real failure too
            }
            if (e.getCause() instanceof Error err) {
                throw err;
            }
            throw e;
        }
    }
}
