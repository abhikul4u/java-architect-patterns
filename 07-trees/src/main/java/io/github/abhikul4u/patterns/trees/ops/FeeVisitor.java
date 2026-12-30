package io.github.abhikul4u.patterns.trees.ops;

import io.github.abhikul4u.patterns.trees.model.Branch;
import io.github.abhikul4u.patterns.trees.model.Group;
import io.github.abhikul4u.patterns.trees.model.NodeVisitor;
import io.github.abhikul4u.patterns.trees.model.Store;
import io.github.abhikul4u.patterns.trees.model.Terminal;

/** The same fee as {@link Fees}, written as a classic Visitor, for comparison. */
public final class FeeVisitor implements NodeVisitor<Long> {

    @Override
    public Long visitGroup(Group group) {
        long total = 0;
        for (Branch child : group.children()) {
            total = Math.addExact(total, child.accept(this));
        }
        return total;
    }

    @Override
    public Long visitStore(Store store) {
        long total = FeeRules.STORE_FEE;
        for (Terminal t : store.children()) {
            total = Math.addExact(total, t.accept(this));
        }
        return total;
    }

    @Override
    public Long visitTerminal(Terminal t) {
        return Math.addExact(t.active() ? FeeRules.ACTIVE_TERMINAL_RENTAL : 0,
                FeeRules.onSettled(t.settledPaise()));
    }
}
