package io.github.abhikul4u.patterns.wrapping.intercept;

import io.github.abhikul4u.patterns.wrapping.core.LogSafe;

import java.lang.reflect.Parameter;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Logs each call with its outcome and duration. Every parameter is masked unless it is marked
 * {@link LogSafe}: masking fails closed, so a new parameter can't leak by being forgotten.
 *
 * <p>Masking happens here, once, at the wrapper, so no developer has to remember it at every log
 * line. And the message is built only when logging is enabled: string building on every call is a
 * real cost on a hot path (see the benchmark).
 */
public final class LoggingInterceptor implements Interceptor {

    private final Consumer<String> sink;
    private final BooleanSupplier enabled;

    public LoggingInterceptor(Consumer<String> sink, BooleanSupplier enabled) {
        this.sink = sink;
        this.enabled = enabled;
    }

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        if (!enabled.getAsBoolean()) {
            return invocation.proceed();
        }
        long start = System.nanoTime();
        String outcome = "ok";
        try {
            return invocation.proceed();
        } catch (Throwable t) {
            outcome = t.getClass().getSimpleName();
            throw t;
        } finally {
            sink.accept(invocation.method().getName() + "(" + describe(invocation) + ") " + outcome
                    + " in " + (System.nanoTime() - start) / 1_000 + " us");
        }
    }

    private static String describe(Invocation invocation) {
        Parameter[] params = invocation.method().getParameters();
        Object[] args = invocation.args();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < args.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            boolean safe = params[i].isAnnotationPresent(LogSafe.class);
            sb.append(safe ? String.valueOf(args[i]) : mask(String.valueOf(args[i])));
        }
        return sb.toString();
    }

    /** "M123456" becomes "M1*****": enough to correlate, not enough to identify. */
    static String mask(String value) {
        return value.length() <= 2 ? "**" : value.substring(0, 2) + "*".repeat(value.length() - 2);
    }

    /** Convenience for tests and examples: always on, collecting lines into a list. */
    public static LoggingInterceptor into(List<String> lines) {
        return new LoggingInterceptor(lines::add, () -> true);
    }
}
