package io.github.abhikul4u.patterns.trees.ops;

import io.github.abhikul4u.patterns.trees.model.Group;
import io.github.abhikul4u.patterns.trees.model.Node;
import io.github.abhikul4u.patterns.trees.model.Store;
import io.github.abhikul4u.patterns.trees.model.Terminal;

import java.util.List;

/**
 * The monthly fee with pattern matching over the sealed hierarchy (Java 21).
 *
 * <p>No {@code accept} methods and no visitor interface: the {@code switch} names each type, and
 * because {@link Node} is sealed, the compiler checks that every type is handled. Add a fourth node
 * type and this file stops compiling until someone decides its fee, which is the guarantee the
 * Visitor pattern was invented to give.
 */
public final class Fees {

    private Fees() {
    }

    public static long monthlyFee(Node node) {
        return switch (node) {
            case Terminal t -> Math.addExact(t.active() ? FeeRules.ACTIVE_TERMINAL_RENTAL : 0,
                    FeeRules.onSettled(t.settledPaise()));
            case Store s -> Math.addExact(FeeRules.STORE_FEE, sum(s.children()));
            case Group g -> sum(g.children());
        };   // no default: a default would silently swallow a new node type
    }

    private static long sum(List<? extends Node> children) {
        long total = 0;
        // A plain loop, like FeeVisitor, so the benchmark compares dispatch, not streams.
        for (Node child : children) {
            total = Math.addExact(total, monthlyFee(child));
        }
        return total;
    }
}
