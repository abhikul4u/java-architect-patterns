package io.github.abhikul4u.patterns.trees.model;

import java.util.List;
import java.util.Objects;

/** A payment terminal: the leaf of the tree, where money is actually taken. */
public record Terminal(String id, String name, long settledPaise, int payments, boolean active) implements Node {

    public Terminal {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        if (settledPaise < 0 || payments < 0) {
            throw new IllegalArgumentException("negative totals for terminal " + id);
        }
    }

    @Override
    public List<Node> children() {
        return List.of();
    }

    @Override
    public <R> R accept(NodeVisitor<R> visitor) {
        return visitor.visitTerminal(this);
    }
}
