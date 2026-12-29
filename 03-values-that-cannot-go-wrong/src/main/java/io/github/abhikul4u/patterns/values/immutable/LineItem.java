package io.github.abhikul4u.patterns.values.immutable;

import io.github.abhikul4u.patterns.values.money.Money;

import java.util.Objects;

/** One line of an order. Immutable, validated, and priced with Money, not a double. */
public record LineItem(String sku, int quantity, Money unitPrice) {

    public LineItem {
        Objects.requireNonNull(sku, "sku");
        Objects.requireNonNull(unitPrice, "unitPrice");
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
    }

    public Money total() {
        return new Money(Math.multiplyExact(unitPrice.minorUnits(), quantity), unitPrice.currency());
    }
}
