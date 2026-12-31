package io.github.abhikul4u.patterns.telling.mediator;

import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Method;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Mediator for the checkout form. The four parts never refer to each other: changing the method
 * can invalidate the offer, show or hide "save this card", and change the Pay button, and every
 * one of those rules lives here, in {@link #recompute()}.
 *
 * <p>The cost is that this class grows with every rule. Keep it about interactions only: prices
 * come from the order, offers from the offer service, and the payment itself from the API.
 */
public final class CheckoutForm implements CheckoutMediator {

    private final long orderPaise;
    private final Map<String, Offer> offers;

    private final MethodPicker method = new MethodPicker(this);
    private final OfferBox offer = new OfferBox(this);
    private final SaveCardOption saveCard = new SaveCardOption(this);
    private final PayButton pay = new PayButton(this);

    private long discountPaise;
    private CheckoutRequest submitted;

    public CheckoutForm(long orderPaise, List<Offer> offers) {
        if (orderPaise <= 0) {
            throw new IllegalArgumentException("order must be positive");
        }
        this.orderPaise = orderPaise;
        this.offers = offers.stream().collect(Collectors.toUnmodifiableMap(Offer::code, Function.identity()));
        recompute();
    }

    @Override
    public void changed(Part part) {
        if (part == pay) {
            submitted = new CheckoutRequest(orderPaise, discountPaise, orderPaise - discountPaise,
                    method.selected().orElseThrow(), offer.code(), saveCard.ticked());
            return;
        }
        recompute();
    }

    private void recompute() {
        Optional<Method> chosen = method.selected();
        saveCard.show(chosen.equals(Optional.of(Method.CARD)));

        discountPaise = 0;
        if (offer.code().isEmpty()) {
            offer.show(true, "");
        } else {
            Offer o = offers.get(offer.code());
            if (o == null) {
                offer.show(false, "This code is not valid");
            } else if (orderPaise < o.minOrderPaise()) {
                offer.show(false, "Needs an order of at least " + rupees(o.minOrderPaise()));
            } else if (o.onlyFor().isPresent() && !o.onlyFor().equals(chosen)) {
                offer.show(false, "Works only with " + o.onlyFor().get());
            } else {
                discountPaise = o.discountOn(orderPaise);
                offer.show(true, "You save " + rupees(discountPaise));
            }
        }

        long payable = orderPaise - discountPaise;
        if (chosen.isEmpty()) {
            pay.show(false, "Choose a payment method");
        } else if (!offer.valid()) {
            pay.show(false, "Fix or remove the offer code");
        } else {
            pay.show(true, "Pay " + rupees(payable) + " with " + chosen.get());
        }
    }

    static String rupees(long paise) {
        return "₹" + paise / 100 + "." + String.format("%02d", paise % 100);
    }

    public MethodPicker method() {
        return method;
    }

    public OfferBox offer() {
        return offer;
    }

    public SaveCardOption saveCard() {
        return saveCard;
    }

    public PayButton pay() {
        return pay;
    }

    public Optional<CheckoutRequest> submitted() {
        return Optional.ofNullable(submitted);
    }
}
