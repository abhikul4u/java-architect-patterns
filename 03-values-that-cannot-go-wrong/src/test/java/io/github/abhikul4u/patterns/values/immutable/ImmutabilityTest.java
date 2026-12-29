package io.github.abhikul4u.patterns.values.immutable;

import io.github.abhikul4u.patterns.values.money.Money;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImmutabilityTest {

    private static LineItem chai(int qty) { return new LineItem("CHAI-250G", qty, Money.of("180.00", "INR")); }

    @Test
    void callerCannotChangeAnOrderThroughTheListItPassedIn() {
        List<LineItem> items = new ArrayList<>(List.of(chai(1)));
        Order order = new Order("ORD-1", items);
        items.add(chai(5));                                   // the caller keeps its reference...
        assertThat(order.items()).hasSize(1);                 // ...but the order didn't change
        assertThatThrownBy(() -> order.items().add(chai(2))).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void withersReturnANewOrderAndKeepTheOld() {
        Order one = new Order("ORD-1", List.of(chai(1)));
        Order two = one.withItem(chai(2));
        assertThat(one.total()).isEqualTo(Money.of("180.00", "INR"));
        assertThat(two.total()).isEqualTo(Money.of("540.00", "INR"));
    }

    @Test
    void anOrderCannotMixCurrencies() {
        LineItem usd = new LineItem("TEA-USD", 1, Money.of("5.00", "USD"));
        assertThatThrownBy(() -> new Order("ORD-2", List.of(chai(1), usd))).hasMessageContaining("one currency");
    }

    @Test
    void aMutableHashMapKeyGetsLost() {
        Map<MutableCartKey, String> carts = new HashMap<>();
        MutableCartKey key = new MutableCartKey("cust-1");
        carts.put(key, "cart with 3 items");
        key.setCustomerId("cust-2");                          // changes the hash code
        assertThat(carts.get(key)).isNull();                  // can't be found any more
        assertThat(carts).hasSize(1);                         // but still takes up memory
    }
}
