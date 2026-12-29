package io.github.abhikul4u.patterns.benchmarks.creating;

import io.github.abhikul4u.patterns.creating.factory.PaymentMethod;
import io.github.abhikul4u.patterns.creating.factory.PaymentProcessor;
import io.github.abhikul4u.patterns.creating.factory.PaymentProcessors;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.lang.reflect.Constructor;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Claim in post 2: how a factory creates objects matters less than people fear, except reflection
 * done on every call. Compared: switch, map of suppliers, and Class.forName plus newInstance per call
 * (common in older plugin code), plus reflection with the Constructor looked up once and cached.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class FactoryStyleBenchmark {

    public PaymentMethod method = PaymentMethod.UPI;

    private final Map<PaymentMethod, Supplier<PaymentProcessor>> suppliers = new EnumMap<>(PaymentMethod.class);
    private Constructor<?> cachedConstructor;

    @org.openjdk.jmh.annotations.Setup
    public void setUp() throws Exception {
        for (PaymentMethod m : PaymentMethod.values()) {
            suppliers.put(m, () -> PaymentProcessors.forMethod(m));
        }
        cachedConstructor = Class.forName("io.github.abhikul4u.patterns.creating.factory.PaymentProcessor$Upi")
                .getDeclaredConstructor();
    }

    @Benchmark
    public PaymentProcessor switchFactory() {
        return PaymentProcessors.forMethod(method);
    }

    @Benchmark
    public PaymentProcessor supplierMap() {
        return suppliers.get(method).get();
    }

    @Benchmark
    public Object reflectionEveryCall() throws Exception {
        return Class.forName("io.github.abhikul4u.patterns.creating.factory.PaymentProcessor$Upi")
                .getDeclaredConstructor().newInstance();
    }

    @Benchmark
    public Object reflectionCachedConstructor() throws Exception {
        return cachedConstructor.newInstance();
    }
}
