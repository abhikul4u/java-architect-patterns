package io.github.abhikul4u.patterns.undo.ledger;

import java.util.Map;

/** A read-only view of one merchant's money. Amounts are in paise. */
public record Account(String merchantId, long balancePaise, Map<String, Long> holds) {

    public Account {
        holds = Map.copyOf(holds);
    }

    public long heldPaise() {
        long total = 0;
        for (long paise : holds.values()) total = Math.addExact(total, paise);
        return total;
    }

    /** What can still be paid out or put on hold. */
    public long availablePaise() {
        return balancePaise - heldPaise();
    }
}
