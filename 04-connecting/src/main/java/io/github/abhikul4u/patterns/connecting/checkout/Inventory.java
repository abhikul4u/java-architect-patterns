package io.github.abhikul4u.patterns.connecting.checkout;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** A subsystem the facade hides: stock reservations. */
public final class Inventory {

    private final Map<String, Integer> available = new ConcurrentHashMap<>();

    public void stock(String sku, int quantity) {
        available.merge(sku, quantity, Integer::sum);
    }

    public boolean reserve(String sku, int quantity) {
        boolean[] ok = {false};
        available.computeIfPresent(sku, (k, have) -> {
            if (have >= quantity) {
                ok[0] = true;
                return have - quantity;
            }
            return have;
        });
        return ok[0];
    }

    public void release(String sku, int quantity) {
        available.merge(sku, quantity, Integer::sum);
    }

    public int available(String sku) {
        return available.getOrDefault(sku, 0);
    }
}
