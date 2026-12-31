package io.github.abhikul4u.patterns.telling.mediator;

import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Method;

import java.util.Objects;
import java.util.Optional;

/** UPI, card or net banking. */
public final class MethodPicker extends Part {

    private Method selected;

    MethodPicker(CheckoutMediator mediator) {
        super(mediator);
    }

    public void select(Method method) {
        selected = Objects.requireNonNull(method, "method");
        mediator.changed(this);
    }

    public Optional<Method> selected() {
        return Optional.ofNullable(selected);
    }
}
