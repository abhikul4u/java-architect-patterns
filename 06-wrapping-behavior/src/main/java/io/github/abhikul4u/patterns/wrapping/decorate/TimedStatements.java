package io.github.abhikul4u.patterns.wrapping.decorate;

import io.github.abhikul4u.patterns.wrapping.core.MerchantStatements;
import io.github.abhikul4u.patterns.wrapping.core.Statement;

import java.time.YearMonth;
import java.util.concurrent.atomic.LongAdder;

/**
 * Decorator: adds timing to any {@link MerchantStatements} without changing it.
 *
 * <p>Same interface in, same interface out, so decorators stack in any order the caller chooses.
 * {@link LongAdder} instead of {@code AtomicLong}: many threads update it, few read it.
 * In production this would record into Micrometer; the shape is the same.
 */
public final class TimedStatements implements MerchantStatements {

    private final MerchantStatements inner;
    private final LongAdder calls = new LongAdder();
    private final LongAdder nanos = new LongAdder();

    public TimedStatements(MerchantStatements inner) {
        this.inner = inner;
    }

    @Override
    public Statement monthly(String merchantId, YearMonth month) {
        long start = System.nanoTime();
        try {
            return inner.monthly(merchantId, month);
        } finally {
            // finally: a failed call is still a call, and slow failures are the ones to see.
            calls.increment();
            nanos.add(System.nanoTime() - start);
        }
    }

    public long calls() {
        return calls.sum();
    }

    public long totalNanos() {
        return nanos.sum();
    }
}
