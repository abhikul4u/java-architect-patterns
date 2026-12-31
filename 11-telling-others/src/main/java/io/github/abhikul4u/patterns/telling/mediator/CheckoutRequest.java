package io.github.abhikul4u.patterns.telling.mediator;

import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Method;

/** What the form hands to the payments API when the payer presses Pay. */
public record CheckoutRequest(long orderPaise, long discountPaise, long payablePaise, Method method,
                              String offerCode, boolean saveCard) {
}
