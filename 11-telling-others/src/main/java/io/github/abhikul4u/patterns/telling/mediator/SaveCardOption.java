package io.github.abhikul4u.patterns.telling.mediator;

/**
 * "Save this card for next time". Shown only for cards, unticked by default, and cleared when it
 * is hidden: saving a card needs the payer's explicit consent, every time it is offered.
 */
public final class SaveCardOption extends Part {

    private boolean visible;
    private boolean ticked;

    SaveCardOption(CheckoutMediator mediator) {
        super(mediator);
    }

    public void tick(boolean value) {
        if (!visible) {
            throw new IllegalStateException("the option is not shown");
        }
        ticked = value;
        mediator.changed(this);
    }

    public boolean visible() {
        return visible;
    }

    public boolean ticked() {
        return ticked;
    }

    void show(boolean show) {
        visible = show;
        if (!show) {
            ticked = false;
        }
    }
}
