package io.github.abhikul4u.patterns.benchmarks.connecting;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.util.concurrent.TimeUnit;

/**
 * Claim in post 4: an adapter's extra method call is close to free when the JIT sees one or two
 * implementations at a call site (it inlines them), and costs more when it sees many
 * ("megamorphic"). The 1,000 calls per operation stand in for a batch of payments being routed.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class CallSiteBenchmark {

    interface FeeRule { long fee(long amountPaise); }

    static final class Upi implements FeeRule { public long fee(long a) { return 0; } }
    static final class Card implements FeeRule { public long fee(long a) { return a * 18 / 1_000; } }
    static final class NetBanking implements FeeRule { public long fee(long a) { return 1_000; } }
    static final class Wallet implements FeeRule { public long fee(long a) { return Math.min(5_000, a * 15 / 1_000); } }

    private static final int N = 1_000;
    private final long[] amounts = new long[N];
    private final Card[] direct = new Card[N];
    private final FeeRule[] mono = new FeeRule[N];
    private final FeeRule[] bi = new FeeRule[N];
    private final FeeRule[] mega = new FeeRule[N];

    @Setup
    public void setUp() {
        FeeRule[] four = {new Upi(), new Card(), new NetBanking(), new Wallet()};
        for (int i = 0; i < N; i++) {
            amounts[i] = 10_000 + i * 37L;
            direct[i] = new Card();
            mono[i] = new Card();
            bi[i] = (i % 2 == 0) ? new Card() : new Upi();
            mega[i] = four[i % 4];
        }
    }

    @Benchmark
    public long directClass() {
        long sum = 0;
        for (int i = 0; i < N; i++) {
            sum += direct[i].fee(amounts[i]);
        }
        return sum;
    }

    @Benchmark
    public long interfaceOneImplementation() {
        long sum = 0;
        for (int i = 0; i < N; i++) {
            sum += mono[i].fee(amounts[i]);
        }
        return sum;
    }

    @Benchmark
    public long interfaceTwoImplementations() {
        long sum = 0;
        for (int i = 0; i < N; i++) {
            sum += bi[i].fee(amounts[i]);
        }
        return sum;
    }

    @Benchmark
    public long interfaceFourImplementations() {
        long sum = 0;
        for (int i = 0; i < N; i++) {
            sum += mega[i].fee(amounts[i]);
        }
        return sum;
    }
}
