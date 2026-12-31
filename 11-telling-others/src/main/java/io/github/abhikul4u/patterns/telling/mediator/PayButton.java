package io.github.abhikul4u.patterns.telling.mediator;

/** Enabled only when the mediator says the form is complete. Its label says what will happen. */
public final class PayButton extends Part {

    private boolean enabled;
    private String label = "";

    PayButton(CheckoutMediator mediator) {
        super(mediator);
    }

    public void press() {
        if (enabled) {
            mediator.changed(this);
        }
    }

    public boolean enabled() {
        return enabled;
    }

    public String label() {
        return label;
    }

    void show(boolean enabled, String label) {
        this.enabled = enabled;
        this.label = label;
    }
}
