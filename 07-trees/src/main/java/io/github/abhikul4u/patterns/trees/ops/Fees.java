package io.github.abhikul4u.patterns.trees.ops;

import io.github.abhikul4u.patterns.trees.model.Group;
import io.github.abhikul4u.patterns.trees.model.Node;
import io.github.abhikul4u.patterns.trees.model.Store;
import io.github.abhikul4u.patterns.trees.model.Terminal;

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
            case Terminal t -> (t.active() ? FeeRules.ACTIVE_TERMINAL_RENTAL : 0) + FeeRules.onSettled(t.settledPaise());
            case Store s -> FeeRules.STORE_FEE + s.children().stream().mapToLong(Fees::monthlyFee).sum();
            case Group g -> g.children().stream().mapToLong(Fees::monthlyFee).sum();
        };   // no default: a default would silently swallow a new node type
    }
}
