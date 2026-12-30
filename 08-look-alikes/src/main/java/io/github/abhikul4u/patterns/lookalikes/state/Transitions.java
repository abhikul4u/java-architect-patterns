package io.github.abhikul4u.patterns.lookalikes.state;

import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Authorize;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Cancel;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Capture;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Decline;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Refund;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Authorized;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Captured;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Created;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Failed;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Refunded;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Voided;

/**
 * The whole payment lifecycle as one pure function, using record patterns and guards (Java 21).
 *
 * <p>Every allowed transition is one line you can read and review. Anything not listed is refused:
 * here the {@code default} throws, so a new state or event is illegal until someone writes its
 * transitions. That is deny by default, the safe direction.
 */
public final class Transitions {

    private record Step(PaymentState state, PaymentEvent event) {
    }

    private Transitions() {
    }

    public static PaymentState apply(PaymentState state, PaymentEvent event) {
        return switch (new Step(state, event)) {
            case Step(Created c, Authorize a) -> new Authorized(c.amountPaise(), a.authCode());
            case Step(Created c, Decline d) -> new Failed(d.reason());
            case Step(Authorized a, Capture c) when c.amountPaise() > 0 && c.amountPaise() <= a.amountPaise() ->
                    new Captured(c.amountPaise(), 0);
            case Step(Authorized a, Cancel c) -> new Voided(a.amountPaise());
            case Step(Captured c, Refund r) when r.amountPaise() > 0 && r.amountPaise() <= c.refundablePaise() -> {
                long refunded = c.refundedPaise() + r.amountPaise();
                yield refunded == c.capturedPaise() ? new Refunded(c.capturedPaise()) : new Captured(c.capturedPaise(), refunded);
            }
            default -> throw new IllegalTransitionException(state, event);
        };
    }

    public static boolean isFinal(PaymentState state) {
        return state instanceof Refunded || state instanceof Voided || state instanceof Failed;
    }
}
