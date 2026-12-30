package io.github.abhikul4u.patterns.benchmarks.wrapping;

import io.github.abhikul4u.patterns.wrapping.core.Caller;
import io.github.abhikul4u.patterns.wrapping.core.CurrentCaller;
import io.github.abhikul4u.patterns.wrapping.core.MerchantStatements;
import io.github.abhikul4u.patterns.wrapping.core.ReportingDatabase;
import io.github.abhikul4u.patterns.wrapping.core.Statement;
import io.github.abhikul4u.patterns.wrapping.decorate.AuthorizingStatements;
import io.github.abhikul4u.patterns.wrapping.decorate.TimedStatements;
import io.github.abhikul4u.patterns.wrapping.intercept.Interceptor;
import io.github.abhikul4u.patterns.wrapping.intercept.Interceptors;
import io.github.abhikul4u.patterns.wrapping.intercept.Invocation;
import io.github.abhikul4u.patterns.wrapping.intercept.LoggingInterceptor;
import io.github.abhikul4u.patterns.wrapping.intercept.ValidationInterceptor;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Claim in post 6: what does a wrapper cost? A direct call, two hand-written decorators, the access
 * check with its caller context, a JDK
 * dynamic proxy with two pass-through interceptors, the same proxy with Bean Validation, and a
 * logging interceptor that builds its message even though nobody reads it. The target is cheap on
 * purpose, so the wrapper's own cost shows. Next to a real database query, all of these are noise,
 * except possibly the last.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class WrappingBenchmark {

    private static final Interceptor PASS = Invocation::proceed;
    private final YearMonth month = YearMonth.of(2026, 11);

    private MerchantStatements direct;
    private MerchantStatements twoDecorators;
    private MerchantStatements guarded;
    private MerchantStatements proxyTwoPassThrough;
    private MerchantStatements proxyValidation;
    private MerchantStatements proxyLoggingOff;
    private MerchantStatements proxyLoggingBuildsAnyway;
    private ValidationInterceptor validation;
    private final Caller caller = Caller.merchant("M100001");

    @Setup
    public void setUp() {
        direct = new ReportingDatabase();
        twoDecorators = new TimedStatements(new TimedStatements(new ReportingDatabase()));
        guarded = new AuthorizingStatements(new ReportingDatabase());
        proxyTwoPassThrough = Interceptors.wrap(MerchantStatements.class, new ReportingDatabase(), List.of(PASS, PASS));
        validation = new ValidationInterceptor();
        proxyValidation = Interceptors.wrap(MerchantStatements.class, new ReportingDatabase(), List.of(validation));
        proxyLoggingOff = Interceptors.wrap(MerchantStatements.class, new ReportingDatabase(),
                List.of(new LoggingInterceptor(line -> { }, () -> false)));
        proxyLoggingBuildsAnyway = Interceptors.wrap(MerchantStatements.class, new ReportingDatabase(),
                List.of(new LoggingInterceptor(line -> { }, () -> true)));    // builds the string, then drops it
    }

    @TearDown
    public void tearDown() {
        validation.close();
    }

    @Benchmark
    public Statement directCall() {
        return direct.monthly("M100001", month);
    }

    @Benchmark
    public Statement twoHandWrittenDecorators() {
        return twoDecorators.monthly("M100001", month);
    }

    /** The access check plus setting and clearing the caller context, as a request would once. */
    @Benchmark
    public Statement accessCheckWithCallerContext() {
        return CurrentCaller.runAs(caller, () -> guarded.monthly("M100001", month));
    }

    @Benchmark
    public Statement dynamicProxyTwoInterceptors() {
        return proxyTwoPassThrough.monthly("M100001", month);
    }

    @Benchmark
    public Statement dynamicProxyWithValidation() {
        return proxyValidation.monthly("M100001", month);
    }

    @Benchmark
    public Statement loggingDisabledAndSkipped() {
        return proxyLoggingOff.monthly("M100001", month);
    }

    @Benchmark
    public Statement loggingMessageBuiltThenDropped() {
        return proxyLoggingBuildsAnyway.monthly("M100001", month);
    }
}
