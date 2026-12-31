package io.github.abhikul4u.patterns.telling.mediator;

/**
 * "Save this card for next time". Shown only for cards, unticked by default, and cleared when it
 * is hidden, so a card is saved only when the payer ticks the box on this screen.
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
