package io.github.abhikul4u.patterns.telling.mediator;

import java.util.Objects;

/**
 * A part of the checkout form. A part knows its mediator and nothing else: when the user changes
 * it, it says so, and the mediator decides what that means for the other parts.
 */
public abstract class Part {

    protected final CheckoutMediator mediator;

    protected Part(CheckoutMediator mediator) {
        this.mediator = Objects.requireNonNull(mediator, "mediator");
    }
}
