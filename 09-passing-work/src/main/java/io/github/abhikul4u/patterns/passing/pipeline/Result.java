package io.github.abhikul4u.patterns.passing.pipeline;

import java.util.Objects;

/**
 * What a filter does with one item: pass it on, skip it on purpose (expected, counted),
 * or reject it as bad input (a person must look). Nothing is dropped without a reason.
 */
public sealed interface Result<T> permits Result.Ok, Result.Skip, Result.Reject {

    record Ok<T>(T value) implements Result<T> {
        public Ok { Objects.requireNonNull(value, "value"); }
    }

    record Skip<T>(String reason) implements Result<T> {
        public Skip { requireReason(reason); }
    }

    record Reject<T>(String reason) implements Result<T> {
        public Reject { requireReason(reason); }
    }

    static <T> Result<T> ok(T value) { return new Ok<>(value); }

    static <T> Result<T> skip(String reason) { return new Skip<>(reason); }

    static <T> Result<T> reject(String reason) { return new Reject<>(reason); }

    private static void requireReason(String reason) {
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("a reason is required");
    }
}
