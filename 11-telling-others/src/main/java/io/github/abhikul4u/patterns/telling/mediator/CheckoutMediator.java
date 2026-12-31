package io.github.abhikul4u.patterns.telling.mediator;

/** The one place that knows how the parts of the checkout form affect each other. */
public interface CheckoutMediator {

    void changed(Part part);
}
