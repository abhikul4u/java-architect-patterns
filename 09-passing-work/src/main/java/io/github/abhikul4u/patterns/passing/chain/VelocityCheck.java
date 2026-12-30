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
 * payments first. Memory is bounded: a payer keeps at most {@code maxAttempts + 1}
 * timestamps, which is enough to answer "more than the limit?", and {@link #evictIdle()}
 * drops payers with nothing left in the window. In production the counters live in a
 * shared store, not in one JVM.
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
        int[] inWindow = new int[1];
        // compute() is atomic per key: two threads for the same payer never interleave here.
        attempts.compute(payment.payerId(), (id, seen) -> {
            Deque<Instant> recent = seen == null ? new ArrayDeque<>() : seen;
            while (!recent.isEmpty() && !recent.peekFirst().isAfter(cutoff)) recent.pollFirst();
            recent.addLast(now);
            while (recent.size() > maxAttempts + 1) recent.pollFirst();
            inWindow[0] = recent.size();
            return recent;
        });
        return inWindow[0] > maxAttempts
                ? Optional.of(new Decision.Review("too many attempts in " + window.toSeconds() + " s"))
                : Optional.empty();
    }

    /** Drops payers with no attempt inside the window. Call it on a schedule. */
    public void evictIdle() {
        Instant cutoff = clock.instant().minus(window);
        for (String payer : attempts.keySet()) {
            attempts.computeIfPresent(payer, (id, recent) -> recent.peekLast().isAfter(cutoff) ? recent : null);
        }
    }

    /** How many payers are held in memory, for monitoring. */
    public int trackedPayers() {
        return attempts.size();
    }
}
