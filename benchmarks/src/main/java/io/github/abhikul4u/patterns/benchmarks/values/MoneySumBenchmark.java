package io.github.abhikul4u.patterns.benchmarks.values;

import io.github.abhikul4u.patterns.values.money.Money;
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

import java.math.BigDecimal;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Claim in post 3: summing a settlement batch of 1,000 amounts. A long in minor units is fastest
 * and exact; Money (a record around a long) costs a little more for its safety; BigDecimal is exact
 * but slower; double is fast and wrong. The point is not that BigDecimal is bad: it is that the
 * representation is a decision with a measurable cost.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class MoneySumBenchmark {

    private long[] paise;
    private Money[] money;
    private BigDecimal[] decimals;
    private double[] doubles;

    @Setup
    public void setUp() {
        Random random = new Random(42);
        int n = 1_000;
        paise = new long[n];
        money = new Money[n];
        decimals = new BigDecimal[n];
        doubles = new double[n];
        for (int i = 0; i < n; i++) {
            long p = 100 + random.nextInt(5_000_000);   // 1 rupee to 50,000 rupees
            paise[i] = p;
            money[i] = Money.ofMinor(p, "INR");
            decimals[i] = BigDecimal.valueOf(p, 2);
            doubles[i] = p / 100.0;
        }
    }

    @Benchmark
    public long longPaise() {
        long sum = 0;
        for (long p : paise) {
            sum = Math.addExact(sum, p);
        }
        return sum;
    }

    @Benchmark
    public Money moneyRecord() {
        Money sum = Money.ofMinor(0, "INR");
        for (Money m : money) {
            sum = sum.plus(m);
        }
        return sum;
    }

    @Benchmark
    public BigDecimal bigDecimal() {
        BigDecimal sum = BigDecimal.ZERO;
        for (BigDecimal d : decimals) {
            sum = sum.add(d);
        }
        return sum;
    }

    @Benchmark
    public double doubleRupees() {
        double sum = 0;
        for (double d : doubles) {
            sum += d;
        }
        return sum;
    }
}
