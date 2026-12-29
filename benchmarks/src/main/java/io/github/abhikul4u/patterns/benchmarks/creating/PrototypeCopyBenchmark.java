package io.github.abhikul4u.patterns.benchmarks.creating;

import io.github.abhikul4u.patterns.creating.prototype.ReceiptTemplate;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Claim in post 2: a correct deep copy costs more than a shallow clone, and that extra cost is the
 * price of not leaking one customer's lines into another's receipt. Measured, not guessed.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class PrototypeCopyBenchmark {

    private final ReceiptTemplate template = new ReceiptTemplate("Sunrise Tea Stall, Pune", "27AAAAA0000A1Z5",
            List.of("Thank you for shopping", "GST included", "Visit again", "Helpline 1800-000-000"));

    @Benchmark
    public ReceiptTemplate shallowClone() {
        return template.shallowClone();
    }

    @Benchmark
    public ReceiptTemplate deepCopy() {
        return template.copy();
    }
}
