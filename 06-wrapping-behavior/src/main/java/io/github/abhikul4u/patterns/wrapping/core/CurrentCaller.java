package io.github.abhikul4u.patterns.wrapping.core;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * Who the current request is for, without passing it through every method. Spring Security's
 * {@code SecurityContextHolder} works the same way.
 *
 * <p>This uses a {@link ThreadLocal} because the baseline is Java 21, where scoped values are
 * still a preview. On Java 25, {@code ScopedValue} (JEP 506, final) is the better fit: the value
 * is immutable, bound only for the duration of {@code runAs}, cheap with virtual threads, and
 * can't leak into the next request that reuses the thread.
 */
public final class CurrentCaller {

    private static final ThreadLocal<Caller> CURRENT = new ThreadLocal<>();

    private CurrentCaller() {
    }

    public static <T> T runAs(Caller caller, Supplier<T> work) {
        Caller previous = CURRENT.get();
        CURRENT.set(caller);
        try {
            return work.get();
        } finally {
            // Always restore: a pooled thread must never carry one merchant's identity into the next request.
            if (previous == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(previous);
            }
        }
    }

    public static Optional<Caller> get() {
        return Optional.ofNullable(CURRENT.get());
    }
}
