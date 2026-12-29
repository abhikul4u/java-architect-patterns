package io.github.abhikul4u.patterns.sharing.pool;

import io.github.abhikul4u.patterns.sharing.pool.BoundedPool.Lease;
import io.github.abhikul4u.patterns.sharing.pool.BoundedPool.PoolExhaustedException;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BoundedPoolTest {

    /** A stand-in for an expensive resource that can break. */
    static final class Parser {
        boolean broken;
    }

    @Test
    void neverCreatesMoreThanMaxAndFailsFastWhenExhausted() throws Exception {
        BoundedPool<Parser> pool = new BoundedPool<>(2, Parser::new, p -> !p.broken);
        try (Lease<Parser> a = pool.borrow(10, TimeUnit.MILLISECONDS);
             Lease<Parser> b = pool.borrow(10, TimeUnit.MILLISECONDS)) {
            assertThat(a.get()).isNotSameAs(b.get());
            assertThatThrownBy(() -> pool.borrow(50, TimeUnit.MILLISECONDS))
                    .isInstanceOf(PoolExhaustedException.class);
        }
        assertThat(pool.createdCount()).isEqualTo(2);
        assertThat(pool.availablePermits()).isEqualTo(2);
    }

    @Test
    void returnedObjectsAreReused() throws Exception {
        BoundedPool<Parser> pool = new BoundedPool<>(1, Parser::new, p -> !p.broken);
        Parser first;
        try (Lease<Parser> lease = pool.borrow(10, TimeUnit.MILLISECONDS)) {
            first = lease.get();
        }
        try (Lease<Parser> lease = pool.borrow(10, TimeUnit.MILLISECONDS)) {
            assertThat(lease.get()).isSameAs(first);
        }
    }

    @Test
    void brokenObjectsAreReplacedNotHandedOut() throws Exception {
        BoundedPool<Parser> pool = new BoundedPool<>(1, Parser::new, p -> !p.broken);
        Parser first;
        try (Lease<Parser> lease = pool.borrow(10, TimeUnit.MILLISECONDS)) {
            first = lease.get();
            first.broken = true; // e.g. a connection the server closed
        }
        try (Lease<Parser> lease = pool.borrow(10, TimeUnit.MILLISECONDS)) {
            assertThat(lease.get()).isNotSameAs(first);
        }
        assertThat(pool.createdCount()).isEqualTo(1);
    }

    @Test
    void aFailedCreationDoesNotLeakAPermit() {
        AtomicInteger attempts = new AtomicInteger();
        BoundedPool<Parser> pool = new BoundedPool<>(1, () -> {
            if (attempts.incrementAndGet() == 1) {
                throw new IllegalStateException("database not reachable yet");
            }
            return new Parser();
        }, p -> true);
        assertThatThrownBy(() -> pool.borrow(10, TimeUnit.MILLISECONDS)).isInstanceOf(IllegalStateException.class);
        assertThat(pool.availablePermits()).isEqualTo(1);
    }

    @Test
    void closingTwiceIsSafeAndUseAfterCloseFails() throws Exception {
        BoundedPool<Parser> pool = new BoundedPool<>(1, Parser::new, p -> true);
        Lease<Parser> lease = pool.borrow(10, TimeUnit.MILLISECONDS);
        lease.close();
        lease.close();
        assertThat(pool.availablePermits()).isEqualTo(1);
        assertThatThrownBy(lease::get).isInstanceOf(IllegalStateException.class);
    }
}
