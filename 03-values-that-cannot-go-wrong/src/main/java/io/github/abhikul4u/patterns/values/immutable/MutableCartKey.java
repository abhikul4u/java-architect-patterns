package io.github.abhikul4u.patterns.values.immutable;

import java.util.Objects;

/**
 * The anti-pattern, kept on purpose: a mutable object used as a {@code HashMap} key.
 * Change a field after inserting it, and its hash code changes, so the map can no longer find it.
 * The entry is still there, using memory, but unreachable by lookup.
 */
public final class MutableCartKey {

    private String customerId;

    public MutableCartKey(String customerId) {
        this.customerId = customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof MutableCartKey k && Objects.equals(customerId, k.customerId);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(customerId);
    }
}
