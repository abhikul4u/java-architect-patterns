package io.github.abhikul4u.patterns.benchmarks.creating;

import io.github.abhikul4u.patterns.creating.builder.Refund;
import io.github.abhikul4u.patterns.creating.factory.PaymentMethod;
import io.github.abhikul4u.patterns.creating.builder.PaymentRequest;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.util.concurrent.TimeUnit;

/**
 * Claim in post 2: a builder costs very little compared with the validation it carries.
 * We compare a record constructor (light validation) with the full builder (validation,
 * defensive copy). Expect the builder to cost more, mostly because of what build() checks.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class BuilderCostBenchmark {

    public long amount = 49_900;

    @Benchmark
    public Refund recordConstructor() {
        return new Refund("pay-1", amount, "duplicate charge");
    }

    @Benchmark
    public PaymentRequest fullBuilder() {
        return PaymentRequest.builder()
                .merchantId("MH-12345678").amountPaise(amount).method(PaymentMethod.UPI)
                .build();
    }
}
