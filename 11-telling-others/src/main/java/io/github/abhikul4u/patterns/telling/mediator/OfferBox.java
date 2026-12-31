package io.github.abhikul4u.patterns.telling.mediator;

import java.util.Locale;

/** Where the payer types an offer code. The mediator says whether it applies, and why not. */
public final class OfferBox extends Part {

    private String code = "";
    private boolean valid = true;
    private String message = "";

    OfferBox(CheckoutMediator mediator) {
        super(mediator);
    }

    public void enter(String text) {
        code = text == null ? "" : text.strip().toUpperCase(Locale.ROOT);
        mediator.changed(this);
    }

    public String code() {
        return code;
    }

    public boolean valid() {
        return valid;
    }

    public String message() {
        return message;
    }

    void show(boolean valid, String message) {
        this.valid = valid;
        this.message = message;
    }
}
