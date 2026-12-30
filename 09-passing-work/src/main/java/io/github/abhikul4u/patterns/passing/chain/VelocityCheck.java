package io.github.abhikul4u.patterns.passing.chain;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sends a payer to review after too many attempts in a sliding window. It has state and
 * writes on every call, so it runs last: the cheaper, stateless checks stop most bad
 * payments first. In production the counters live in a shared store, not in one JVM.
 */
public final class VelocityCheck implements RiskCheck {

    private final int maxAttempts;
    private final Duration window;
    private final Clock clock;
    private final ConcurrentHashMap<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();

    public VelocityCheck(int maxAttempts, Duration window, Clock clock) {
        if (maxAttempts < 1) throw new IllegalArgumentException("maxAttempts must be at least 1");
        if (window == null || window.isNegative() || window.isZero()) throw new IllegalArgumentException("window must be positive");
        this.maxAttempts = maxAttempts;
        this.window = window;
        this.clock = Objects.requireNonNull(clock);
    }

    @Override public String name() { return "velocity"; }

    @Override
    public Optional<Decision.Stop> check(PaymentRequest payment) {
        Instant now = clock.instant();
        Instant cutoff = now.minus(window);
        Deque<Instant> seen = attempts.computeIfAbsent(payment.payerId(), id -> new ArrayDeque<>());
        synchronized (seen) {
            while (!seen.isEmpty() && !seen.peekFirst().isAfter(cutoff)) seen.pollFirst();
            seen.addLast(now);
            return seen.size() > maxAttempts
                    ? Optional.of(new Decision.Review("too many attempts in " + window.toSeconds() + " s"))
                    : Optional.empty();
        }
    }
}
