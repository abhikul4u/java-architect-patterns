package io.github.abhikul4u.patterns.passing.chain.classic;

import io.github.abhikul4u.patterns.passing.chain.Decision;
import io.github.abhikul4u.patterns.passing.chain.PaymentRequest;
import io.github.abhikul4u.patterns.passing.chain.RiskCheck;

import java.util.Objects;
import java.util.Optional;

/**
 * The textbook form: each handler holds a link to the next one. It works, but the order
 * lives in wiring code, nothing records which handler decided, and the chain is mutable:
 * {@code a.then(b); b.then(a);} makes a loop that recurses until the stack overflows.
 * Kept for comparison with {@code RiskChain}.
 */
public abstract class LinkedCheck {

    private LinkedCheck next;

    /** Links the next handler and returns it, so calls can be chained. */
    public final LinkedCheck then(LinkedCheck next) {
        this.next = Objects.requireNonNull(next);
        return next;
    }

    public final Decision handle(PaymentRequest payment) {
        Optional<Decision.Stop> stop = check(payment);
        if (stop.isPresent()) return stop.get();
        return next == null ? new Decision.Allow() : next.handle(payment);
    }

    protected abstract Optional<Decision.Stop> check(PaymentRequest payment);

    /** Wraps a {@link RiskCheck} as a linked handler. */
    public static LinkedCheck of(RiskCheck check) {
        Objects.requireNonNull(check);
        return new LinkedCheck() {
            @Override protected Optional<Decision.Stop> check(PaymentRequest payment) {
                return check.check(payment);
            }
        };
    }
}
