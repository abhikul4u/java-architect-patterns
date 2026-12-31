package io.github.abhikul4u.patterns.undo.ledger;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The ledger's state: balances, holds, and what is needed to check reversals. Mutable, and
 * changed only by {@link Ledger#apply}, under the service's lock. {@link #copy()} is the deep
 * copy a snapshot needs; its cost grows with the number of merchants and commands.
 */
public final class Books {

    final Map<String, Long> balances = new HashMap<>();
    final Map<String, Map<String, Long>> holds = new HashMap<>();
    final Map<String, Command> applied = new HashMap<>();
    final Set<String> reversed = new HashSet<>();
    /** Every hold ever placed, by merchant and hold id, with its amount: ids are never reused. */
    final Map<String, Long> holdsPlaced = new HashMap<>();

    public Account account(String merchantId) {
        return new Account(merchantId, balances.getOrDefault(merchantId, 0L),
                holds.getOrDefault(merchantId, Map.of()));
    }

    public int merchants() {
        return balances.size();
    }

    public Books copy() {
        Books copy = new Books();
        copy.balances.putAll(balances);
        holds.forEach((merchant, h) -> copy.holds.put(merchant, new HashMap<>(h)));
        copy.applied.putAll(applied);
        copy.reversed.addAll(reversed);
        copy.holdsPlaced.putAll(holdsPlaced);
        return copy;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Books b && balances.equals(b.balances) && holds.equals(b.holds)
                && applied.equals(b.applied) && reversed.equals(b.reversed) && holdsPlaced.equals(b.holdsPlaced);
    }

    @Override
    public int hashCode() {
        return Objects.hash(balances, holds, applied, reversed, holdsPlaced);
    }
}
