package io.github.abhikul4u.patterns.benchmarks.sharing;

import io.github.abhikul4u.patterns.sharing.flyweight.MerchantValidator;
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

import java.util.concurrent.TimeUnit;

/**
 * Claim in post 1: String.matches compiles the regex on every call, while a shared
 * precompiled Pattern (a flyweight) only creates a cheap Matcher per call.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class RegexReuseBenchmark {

    @Param({"MH-12345678", "not-a-merchant"})
    public String merchantId;

    @Benchmark
    public boolean compileEveryCall() {
        return MerchantValidator.isValidSlow(merchantId);
    }

    @Benchmark
    public boolean sharedPattern() {
        return MerchantValidator.isValid(merchantId);
    }
}
