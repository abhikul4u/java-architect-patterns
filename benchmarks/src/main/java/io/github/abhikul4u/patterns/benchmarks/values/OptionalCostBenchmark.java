package io.github.abhikul4u.patterns.benchmarks.values;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * Claim in post 3: Optional as a return type costs very little, often nothing once the JIT has
 * removed the allocation. Measured for a present and an absent value.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class OptionalCostBenchmark {

    @Param({"asha@example.com", ""})
    public String stored;

    private String lookup() {
        return stored.isEmpty() ? null : stored;
    }

    @Benchmark
    public int nullCheck() {
        String email = lookup();
        return email != null ? email.length() : 0;
    }

    @Benchmark
    public int optionalChain() {
        return Optional.ofNullable(lookup()).map(String::length).orElse(0);
    }
}
