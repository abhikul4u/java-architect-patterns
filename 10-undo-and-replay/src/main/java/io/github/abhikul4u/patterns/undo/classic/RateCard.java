package io.github.abhikul4u.patterns.undo.classic;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * A large, mutable rate card: a rate in basis points per merchant category code. Kept to
 * compare two ways of undoing an edit to big state: a full snapshot ({@link Snapshot}), whose
 * cost grows with the card, and a command that remembers only what it changed ({@link RateEdits}).
 */
public final class RateCard {

    /** A full copy of the card. Opaque outside this class. */
    public static final class Snapshot {
        private final Map<String, Integer> rates;

        private Snapshot(Map<String, Integer> rates) {
            this.rates = rates;
        }
    }

    private final Map<String, Integer> bps = new HashMap<>();

    public Integer rate(String category) {
        return bps.get(category);
    }

    public void set(String category, int basisPoints) {
        Objects.requireNonNull(category, "category");
        if (basisPoints < 0 || basisPoints > 1_000) throw new IllegalArgumentException("rate must be 0 to 1,000 basis points");
        bps.put(category, basisPoints);
    }

    public void remove(String category) {
        bps.remove(category);
    }

    public int size() {
        return bps.size();
    }

    public Snapshot snapshot() {
        return new Snapshot(new HashMap<>(bps));
    }

    public void restore(Snapshot snapshot) {
        bps.clear();
        bps.putAll(snapshot.rates);
    }
}
