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
        int seed = Math.abs((merchantId + month).hashCode());
        return new Statement(merchantId, month, 1_00_000_00L + seed % 50_00_000_00L, 100 + seed % 900);
    }

    public int queries() {
        return queries.get();
    }
}
