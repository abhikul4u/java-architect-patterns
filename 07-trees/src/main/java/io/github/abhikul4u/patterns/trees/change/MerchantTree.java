package io.github.abhikul4u.patterns.trees.change;

import io.github.abhikul4u.patterns.trees.access.AccessDeniedException;
import io.github.abhikul4u.patterns.trees.access.Scope;
import io.github.abhikul4u.patterns.trees.access.TreeIndex;
import io.github.abhikul4u.patterns.trees.model.Group;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The live merchant hierarchy: an immutable tree behind one atomic reference.
 *
 * <p>Readers take {@link #current()} and keep a whole, consistent version for as long as they need
 * it, with no locks. A move builds the next version by path copying and installs it only if nobody
 * else changed the tree in the meantime (optimistic concurrency, compare and set). The audit entry
 * is written only after the new version is installed, so the log never records a move that lost.
 */
public final class MerchantTree {

    public record Version(long number, Group root, TreeIndex index) {
    }

    private final AtomicReference<Version> current;
    private final List<MoveRecord> audit = new CopyOnWriteArrayList<>();
    private final Clock clock;
    private final int maxDepth;

    public MerchantTree(Group root, Clock clock, int maxDepth) {
        this.current = new AtomicReference<>(new Version(1, root, TreeIndex.of(root)));
        this.clock = clock;
        this.maxDepth = maxDepth;
    }

    public Version current() {
        return current.get();
    }

    /**
     * Moves a store or group under another group. The caller must be allowed to see both the thing
     * being moved and its destination, checked against the version they read.
     */
    public Version move(Scope scope, String branchId, String newParentId, long expectedVersion) {
        Version before = current.get();
        if (before.number() != expectedVersion) {
            throw new StaleVersionException(expectedVersion, before.number());
        }
        if (!scope.covers(before.index(), branchId) || !scope.covers(before.index(), newParentId)) {
            throw new AccessDeniedException(branchId);
        }
        String from = before.index().parentOf(branchId).orElse(null);
        Group moved = Moves.move(before.index(), branchId, newParentId, maxDepth);
        Version after = new Version(before.number() + 1, moved, TreeIndex.of(moved));
        if (!current.compareAndSet(before, after)) {
            throw new StaleVersionException(expectedVersion, current.get().number());
        }
        audit.add(new MoveRecord(after.number(), clock.instant(), scope.actor(),
                branchId, from, newParentId));
        return after;
    }

    /**
     * Successful moves in version order. Two moves can install their versions in one order and
     * append in the other, so the list is sorted by the version each record carries. In a database,
     * write the new tree state and its audit row in one transaction instead.
     */
    public List<MoveRecord> audit() {
        return audit.stream().sorted(Comparator.comparingLong(MoveRecord::version)).toList();
    }
}
