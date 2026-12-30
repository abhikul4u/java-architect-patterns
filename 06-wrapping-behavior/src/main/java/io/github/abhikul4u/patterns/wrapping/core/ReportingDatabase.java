package io.github.abhikul4u.patterns.wrapping.core;

import java.time.YearMonth;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Stand-in for the expensive real thing: a query over a month of settlements in the reporting
 * database. It returns stable, made-up numbers and counts how often it was asked, so tests can
 * see exactly which wrapper let a call through.
 */
public final class ReportingDatabase implements MerchantStatements {

    private final AtomicInteger queries = new AtomicInteger();

    @Override
    public Statement monthly(String merchantId, YearMonth month) {
        queries.incrementAndGet();
        // floorMod, not Math.abs: Math.abs(Integer.MIN_VALUE) is still negative.
        int seed = Math.floorMod((merchantId + month).hashCode(), Integer.MAX_VALUE);
        return new Statement(merchantId, month, 1_00_000_00L + seed % 50_00_000_00L, 100 + seed % 900);
    }

    public int queries() {
        return queries.get();
    }
}
