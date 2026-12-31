package io.github.abhikul4u.patterns.telling.mediator;

import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Method;

import java.util.Objects;
import java.util.Optional;

/**
 * An offer: a percentage off up to a cap, above a minimum order, optionally for one payment
 * method only (a bank's card offer, say).
 */
public record Offer(String code, Optional<Method> onlyFor, int percentOff, long capPaise, long minOrderPaise) {

    public Offer {
        if (code == null || !code.matches("[A-Z0-9]{3,20}")) {
            throw new IllegalArgumentException("code must be 3 to 20 upper-case letters or digits");
        }
        Objects.requireNonNull(onlyFor, "onlyFor");
        if (percentOff < 1 || percentOff > 100) {
            throw new IllegalArgumentException("percentOff must be 1 to 100");
        }
        if (capPaise <= 0 || minOrderPaise < 0) {
            throw new IllegalArgumentException("cap must be positive and minimum order not negative");
        }
    }

    long discountOn(long orderPaise) {
        return Math.min(capPaise, orderPaise * percentOff / 100);
    }
}
