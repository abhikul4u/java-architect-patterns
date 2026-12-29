package io.github.abhikul4u.patterns.benchmarks.sharing;

import io.github.abhikul4u.patterns.sharing.pool.BoundedPool;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Threads;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.infra.Blackhole;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.TimeUnit;

/**
 * Honest counterpoint in post 1: pooling only pays when creation is expensive.
 * MessageDigest is cheap to create, so pooling it is usually not worth the complexity.
 * Expect "createEveryCall" to be competitive; that is the point.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@Threads(4)
@State(Scope.Benchmark)
public class PoolBorrowBenchmark {

    private final byte[] payload = "order=ORD-1|amount=49900|currency=INR".getBytes();

    private final BoundedPool<MessageDigest> pool = new BoundedPool<>(8, PoolBorrowBenchmark::sha256, d -> true);

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Benchmark
    public void createEveryCall(Blackhole bh) {
        bh.consume(sha256().digest(payload));
    }

    @Benchmark
    public void borrowFromPool(Blackhole bh) throws Exception {
        try (BoundedPool.Lease<MessageDigest> lease = pool.borrow(1, TimeUnit.SECONDS)) {
            bh.consume(lease.get().digest(payload));
        }
    }
}
