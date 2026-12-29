package io.github.abhikul4u.patterns.sharing.pool;

import java.util.Objects;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Object Pool, written out so its moving parts are visible. In production, use the pool your
 * library already gives you (HikariCP for JDBC, the HTTP client's connection pool, an executor
 * for platform threads). This class exists to show what those pools do for you.
 *
 * <p>The four things every real pool must get right, all shown here:
 * <ol>
 *   <li><b>A hard upper bound</b>: a {@link Semaphore} holds one permit per object.</li>
 *   <li><b>Waiting with a deadline</b>: a borrower that cannot get an object in time fails
 *       fast instead of hanging the request thread.</li>
 *   <li><b>Validation</b>: a broken object is thrown away and replaced, never handed out.</li>
 *   <li><b>Guaranteed return</b>: borrowing returns a {@link Lease} that is
 *       {@link AutoCloseable}, so try-with-resources returns the object even on exceptions.
 *       A borrowed object that is never returned is a leak, and leaks exhaust pools.</li>
 * </ol>
 *
 * @param <T> the pooled resource, for example a parser, a buffer or a connection
 */
public final class BoundedPool<T> {

    private final Supplier<T> factory;
    private final Predicate<T> validator;
    private final Semaphore permits;
    private final ConcurrentLinkedQueue<T> idle = new ConcurrentLinkedQueue<>();
    private final AtomicInteger created = new AtomicInteger();
    private final int maxSize;

    public BoundedPool(int maxSize, Supplier<T> factory, Predicate<T> validator) {
        if (maxSize < 1) {
            throw new IllegalArgumentException("maxSize must be at least 1");
        }
        this.maxSize = maxSize;
        this.factory = Objects.requireNonNull(factory);
        this.validator = Objects.requireNonNull(validator);
        this.permits = new Semaphore(maxSize, true); // fair: first to wait, first served
    }

    /**
     * Borrows an object, waiting at most {@code timeout}.
     *
     * @throws PoolExhaustedException if no object becomes free in time
     */
    public Lease<T> borrow(long timeout, TimeUnit unit) throws InterruptedException {
        if (!permits.tryAcquire(timeout, unit)) {
            throw new PoolExhaustedException("All " + maxSize + " objects are in use; waited " + timeout + " " + unit);
        }
        try {
            T object;
            while ((object = idle.poll()) != null) {
                if (validator.test(object)) {
                    return new Lease<>(this, object);
                }
                created.decrementAndGet(); // broken: drop it and keep looking
            }
            object = factory.get();       // nothing idle and valid: create within the bound
            created.incrementAndGet();
            return new Lease<>(this, object);
        } catch (RuntimeException e) {
            permits.release();            // never lose a permit when creation fails
            throw e;
        }
    }

    private void giveBack(T object) {
        idle.offer(object);
        permits.release();
    }

    /** Objects created and not yet discarded. Never exceeds the maximum size. */
    public int createdCount() {
        return created.get();
    }

    /** Objects that can be borrowed right now without waiting. */
    public int availablePermits() {
        return permits.availablePermits();
    }

    /**
     * A borrowed object. Close it, ideally with try-with-resources, to return it.
     * Closing twice is safe; using the object after close is a bug the pool cannot catch.
     */
    public static final class Lease<T> implements AutoCloseable {
        private final BoundedPool<T> pool;
        private final T object;
        private final AtomicBoolean returned = new AtomicBoolean();

        private Lease(BoundedPool<T> pool, T object) {
            this.pool = pool;
            this.object = object;
        }

        public T get() {
            if (returned.get()) {
                throw new IllegalStateException("Lease already returned");
            }
            return object;
        }

        @Override
        public void close() {
            if (returned.compareAndSet(false, true)) {
                pool.giveBack(object);
            }
        }
    }

    /** Thrown when the pool stays full for the whole wait. Callers should fail the request, not retry in a loop. */
    public static final class PoolExhaustedException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public PoolExhaustedException(String message) {
            super(message);
        }
    }
}
