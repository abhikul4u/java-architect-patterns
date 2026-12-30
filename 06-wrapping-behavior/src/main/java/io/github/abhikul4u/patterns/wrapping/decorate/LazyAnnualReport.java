package io.github.abhikul4u.patterns.wrapping.decorate;

import io.github.abhikul4u.patterns.wrapping.core.MerchantStatements;
import io.github.abhikul4u.patterns.wrapping.core.Statement;

import java.time.Year;
import java.time.YearMonth;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Virtual proxy: looks like a finished report, but builds the real one only when someone reads it.
 *
 * <p>A merchant dashboard shows a list of years; most people never open the old ones, so we don't
 * pay for twelve queries per year up front. The build is thread-safe and happens once, using
 * double-checked locking on a volatile field (post 1 compares this with the holder idiom).
 *
 * <p>The lock is a {@link ReentrantLock}, not {@code synchronized}: the build makes blocking
 * database calls, and on Java 21 a virtual thread blocking inside {@code synchronized} pins its
 * carrier thread (fixed in JDK 24 by JEP 491). On Java 25, {@code StableValue} (preview) is
 * designed for exactly this kind of lazy, set-once value.
 */
public final class LazyAnnualReport implements AnnualReport {

    private record Built(long totalPaise, int payments) {
    }

    private final MerchantStatements statements;
    private final String merchantId;
    private final Year year;
    private final AtomicInteger builds = new AtomicInteger();
    private final ReentrantLock lock = new ReentrantLock();
    private volatile Built built;

    public LazyAnnualReport(MerchantStatements statements, String merchantId, Year year) {
        this.statements = statements;
        this.merchantId = merchantId;
        this.year = year;
    }

    @Override
    public long totalPaise() {
        return report().totalPaise();
    }

    @Override
    public int payments() {
        return report().payments();
    }

    public boolean isBuilt() {
        return built != null;
    }

    public int builds() {
        return builds.get();
    }

    /** If a query fails, nothing is stored, so the next reader tries again. */
    private Built buildFromTwelveMonthlyStatements() {
        long paise = 0;
        int payments = 0;
        for (int m = 1; m <= 12; m++) {
            Statement s = statements.monthly(merchantId, YearMonth.of(year.getValue(), m));
            paise += s.settledPaise();
            payments += s.payments();
        }
        return new Built(paise, payments);
    }

    private Built report() {
        Built b = built;
        if (b == null) {
            lock.lock();
            try {
                b = built;
                if (b == null) {
                    built = b = buildFromTwelveMonthlyStatements();
                    builds.incrementAndGet();               // counted only once it succeeded
                }
            } finally {
                lock.unlock();
            }
        }
        return b;
    }
}
