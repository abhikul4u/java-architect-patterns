package io.github.abhikul4u.patterns.integrating.webhook;

import java.time.Clock;

/**
 * A minimal token bucket: up to {@code burst} requests at once, refilled at {@code perSecond}.
 * Enough to show where a quota sits in the gate; post 24 covers rate limiting properly,
 * including limits shared across several instances.
 */
final class TokenBucket {

    private final double perSecond;
    private final double burst;
    private final Clock clock;
    private double tokens;
    private long lastNanos;

    TokenBucket(double perSecond, double burst, Clock clock) {
        this.perSecond = perSecond;
        this.burst = burst;
        this.clock = clock;
        this.tokens = burst;
        this.lastNanos = nanos();
    }

    synchronized boolean tryAcquire() {
        long now = nanos();
        tokens = Math.min(burst, tokens + (now - lastNanos) / 1e9 * perSecond);
        lastNanos = now;
        if (tokens >= 1) {
            tokens -= 1;
            return true;
        }
        return false;
    }

    private long nanos() {
        var i = clock.instant();
        return i.getEpochSecond() * 1_000_000_000L + i.getNano();
    }
}
