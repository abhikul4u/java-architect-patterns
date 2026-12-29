package io.github.abhikul4u.patterns.benchmarks.sharing;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

/**
 * Claim in post 1: DateTimeFormatter is immutable and thread-safe, so one shared constant
 * is enough. Building it per call (a common habit in receipt and report code) wastes time.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class FormatterReuseBenchmark {

    private static final DateTimeFormatter RECEIPT_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    private final LocalDateTime paidAt = LocalDateTime.of(2026, 10, 20, 19, 45);

    @Benchmark
    public String buildFormatterEveryCall() {
        return paidAt.format(DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a"));
    }

    @Benchmark
    public String sharedFormatter() {
        return paidAt.format(RECEIPT_TIME);
    }
}
