package io.github.abhikul4u.patterns.telling.mediator;

import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Method;

/**
 * What the form hands to the payments API when the payer presses Pay. The amounts say what the
 * payer was shown. The server recomputes the discount and the payable amount from the order and
 * the offer code, and refuses the payment if they differ: it never charges what a browser says.
 */
public record CheckoutRequest(long orderPaise, long discountPaise, long payablePaise, Method method,
                              String offerCode, boolean saveCard) {
}
