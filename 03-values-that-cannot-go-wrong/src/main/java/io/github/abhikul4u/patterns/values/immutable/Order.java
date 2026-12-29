package io.github.abhikul4u.patterns.values.immutable;

import io.github.abhikul4u.patterns.values.money.Money;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * An immutable order. A record is only shallowly immutable, so the list is copied on the way in;
 * without {@code List.copyOf}, the caller could keep a reference and change the order afterwards.
 * Changes return a new order ("withers"), which makes history and concurrency simple.
 */
public record Order(String orderId, List<LineItem> items) {

    public Order {
        Objects.requireNonNull(orderId, "orderId");
        items = List.copyOf(items);           // copies, and rejects null elements
        if (items.isEmpty()) {
            throw new IllegalArgumentException("an order needs at least one item");
        }
        long currencies = items.stream().map(i -> i.unitPrice().currency()).distinct().count();
        if (currencies > 1) {
            throw new IllegalArgumentException("all items in an order must use one currency");
        }
    }

    public Order withItem(LineItem item) {
        List<LineItem> more = new ArrayList<>(items);
        more.add(item);
        return new Order(orderId, more);
    }

    public Money total() {
        return items.stream().map(LineItem::total).reduce(Money::plus).orElseThrow();
    }
}
