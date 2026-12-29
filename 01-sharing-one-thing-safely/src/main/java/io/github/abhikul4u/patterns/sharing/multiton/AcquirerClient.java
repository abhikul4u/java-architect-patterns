package io.github.abhikul4u.patterns.sharing.multiton;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A client for one acquirer. Expensive to create in real life (TLS context, connection pool,
 * credentials), cheap to reuse, and safe to share between threads.
 *
 * <p>The network call is simulated so the example runs without a partner sandbox.
 */
public final class AcquirerClient {

    private final Acquirer acquirer;
    /** Enforces the partner's agreed limit for this client only. */
    private final Semaphore permits;
    private final AtomicLong calls = new AtomicLong();

    AcquirerClient(Acquirer acquirer) {
        this.acquirer = acquirer;
        this.permits = new Semaphore(acquirer.maxConcurrentCalls(), true);
    }

    public Acquirer acquirer() {
        return acquirer;
    }

    /**
     * Sends an authorization, waiting at most {@code waitMillis} for a free slot.
     *
     * @return a simulated authorization code
     * @throws IllegalStateException if the partner limit stays full for the whole wait
     */
    public String authorize(String paymentId, long amountPaise, long waitMillis) throws InterruptedException {
        if (!permits.tryAcquire(waitMillis, TimeUnit.MILLISECONDS)) {
            throw new IllegalStateException(acquirer + " is at its concurrency limit; try later");
        }
        try {
            calls.incrementAndGet();
            return acquirer.name() + "-AUTH-" + paymentId + "-" + amountPaise;
        } finally {
            permits.release();
        }
    }

    public long callCount() {
        return calls.get();
    }
}
