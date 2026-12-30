package io.github.abhikul4u.patterns.lookalikes.state;

/** The event is not allowed in the current state, or breaks its rules (such as refunding too much). */
public final class IllegalTransitionException extends RuntimeException {

    public IllegalTransitionException(PaymentState state, PaymentEvent event) {
        super(event.name() + " is not allowed in state " + state.name());
    }
}
