package io.github.abhikul4u.patterns.trees.model;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** A store with its payment terminals, in id order. Only terminals may sit under a store: the type says so. */
public record Store(String id, String name, String city, List<Terminal> children) implements Branch {

    public Store {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(city, "city");
        children = List.copyOf(children).stream().sorted(Comparator.comparing(Terminal::id)).toList();
        Set<String> seen = new HashSet<>();
        for (Terminal t : children) {
            if (!seen.add(t.id())) {
                throw new IllegalArgumentException("duplicate terminal " + t.id() + " in " + id);
            }
        }
    }

    @Override
    public long settledPaise() {
        long total = 0;
        for (Terminal t : children) {
            total = Math.addExact(total, t.settledPaise());
        }
        return total;
    }

    @Override
    public <R> R accept(NodeVisitor<R> visitor) {
        return visitor.visitStore(this);
    }
}
