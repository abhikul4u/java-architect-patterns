package io.github.abhikul4u.patterns.trees.model;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A group of groups and stores: an enterprise merchant, a region, a franchise.
 *
 * <p>Immutable, like every node here. A change produces a new tree that shares every untouched
 * subtree with the old one (see {@code change.Moves}), so old versions stay valid for audit and for
 * readers who are still using them.
 *
 * <p>Children are kept in id order. A database returns rows in no particular order unless the query
 * says {@code ORDER BY}, so without this the same data could build two trees that render, total and
 * compare differently.
 *
 * <p>Note: record {@code equals}, {@code hashCode} and {@code toString} recurse through children.
 * On a very deep tree they overflow the stack, just like any recursive walk (see {@code DeepTreeTest}).
 */
public record Group(String id, String name, List<Branch> children) implements Branch {

    public Group {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        children = List.copyOf(children).stream()
                .sorted(Comparator.comparing(Branch::id))
                .toList();
        Set<String> seen = new HashSet<>();
        for (Branch child : children) {
            if (!seen.add(child.id())) {
                throw new IllegalArgumentException("duplicate child " + child.id() + " under " + id);
            }
        }
    }

    /** Classic Composite: a group's total is the sum of its children's totals, asked recursively. */
    @Override
    public long settledPaise() {
        long total = 0;
        for (Branch child : children) {
            total = Math.addExact(total, child.settledPaise());   // overflow is an error, not a wrap (post 3)
        }
        return total;
    }

    @Override
    public <R> R accept(NodeVisitor<R> visitor) {
        return visitor.visitGroup(this);
    }

    public Group withChildren(List<Branch> newChildren) {
        return new Group(id, name, newChildren);
    }
}
