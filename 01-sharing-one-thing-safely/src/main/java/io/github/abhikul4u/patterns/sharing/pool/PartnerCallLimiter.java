package io.github.abhikul4u.patterns.sharing.pool;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * With virtual threads, limit the resource, not the threads.
 *
 * <p>Platform threads are expensive, so we pool them. Virtual threads are cheap, and the JDK's
 * guidance (JEP 444) is that they should never be pooled: create one per task. What still needs
 * a limit is the scarce thing the tasks use, here a partner API that allows a fixed number of
 * calls in flight. A {@link Semaphore} expresses exactly that.
 *
 * <p>Business need: at settlement time the platform checks thousands of payment statuses with a
 * partner that allows {@code maxInFlight} concurrent calls.
 */
public final class PartnerCallLimiter {

    private final Semaphore inFlight;
    private final AtomicInteger peak = new AtomicInteger();
    private final AtomicInteger current = new AtomicInteger();

    public PartnerCallLimiter(int maxInFlight) {
        this.inFlight = new Semaphore(maxInFlight);
    }

    /**
     * Runs {@code call} for every id on its own virtual thread, never more than the limit at once.
     *
     * @return results in the same order as {@code ids}
     */
    public <R> List<R> callAll(List<String> ids, Function<String, R> call) throws InterruptedException, ExecutionException {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<R>> futures = new ArrayList<>(ids.size());
            for (String id : ids) {
                futures.add(executor.submit(() -> {
                    inFlight.acquire();               // the scarce resource is guarded, not the thread
                    try {
                        peak.accumulateAndGet(current.incrementAndGet(), Math::max);
                        return call.apply(id);
                    } finally {
                        current.decrementAndGet();
                        inFlight.release();
                    }
                }));
            }
            List<R> results = new ArrayList<>(ids.size());
            for (Future<R> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    /** The highest number of calls that were in flight at the same time. Useful in tests and metrics. */
    public int peakInFlight() {
        return peak.get();
    }
}
