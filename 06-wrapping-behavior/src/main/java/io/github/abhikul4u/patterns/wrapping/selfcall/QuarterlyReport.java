package io.github.abhikul4u.patterns.wrapping.selfcall;

import java.time.YearMonth;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A plain class, the way most Spring services are written, to show the self-invocation trap.
 *
 * <p>When Spring wraps this class in a proxy (for {@code @Transactional}, {@code @Cacheable},
 * {@code @Validated} or your own aspect), {@link #quarter} reaches the real object through the
 * proxy, but its three calls to {@link #monthly} use {@code this}: the real object, not the proxy.
 * None of those three calls is advised. See {@code SelfInvocationTest}.
 */
public class QuarterlyReport {

    private final AtomicInteger monthlyCalls = new AtomicInteger();

    public long monthly(String merchantId, YearMonth month) {
        monthlyCalls.incrementAndGet();
        return Math.floorMod((merchantId + month).hashCode(), 1_000_000);   // never negative, unlike Math.abs
    }

    public long quarter(String merchantId, YearMonth firstMonth) {
        long total = 0;
        for (int i = 0; i < 3; i++) {
            total += monthly(merchantId, firstMonth.plusMonths(i));   // this.monthly(): bypasses the proxy
        }
        return total;
    }

    public int monthlyCalls() {
        return monthlyCalls.get();
    }
}
