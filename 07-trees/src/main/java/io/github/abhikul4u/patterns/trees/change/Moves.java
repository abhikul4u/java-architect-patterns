package io.github.abhikul4u.patterns.trees.change;

import io.github.abhikul4u.patterns.trees.access.TreeIndex;
import io.github.abhikul4u.patterns.trees.model.Branch;
import io.github.abhikul4u.patterns.trees.model.Group;
import io.github.abhikul4u.patterns.trees.model.Node;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * Moving a store or a region to another group, without mutating anything.
 *
 * <p>Path copying: only the nodes on the path from the root to the old parent, and from the root to
 * the new parent, are copied. Every other subtree is shared, untouched, by the old and new trees.
 * Moving one store in a tree of 5,000 nodes copies a handful of groups, not 5,000 nodes, and anyone
 * still reading the old tree sees a complete, consistent old tree.
 */
public final class Moves {

    private Moves() {
    }

    public static Group move(TreeIndex index, String branchId, String newParentId, int maxDepth) {
        Group root = (Group) index.root();
        if (branchId.equals(root.id())) {
            throw new IllegalArgumentException("the root can't be moved");
        }
        Node node = index.find(branchId).orElseThrow(() -> new IllegalArgumentException("no node " + branchId));
        if (!(node instanceof Branch branch)) {
            throw new IllegalArgumentException(branchId + " is a terminal; move terminals between stores instead");
        }
        Node target = index.find(newParentId).orElseThrow(() -> new IllegalArgumentException("no node " + newParentId));
        if (!(target instanceof Group)) {
            throw new IllegalArgumentException(newParentId + " is not a group");
        }
        String oldParentId = index.parentOf(branchId).orElseThrow();
        if (oldParentId.equals(newParentId)) {
            throw new IllegalArgumentException(branchId + " is already under " + newParentId);
        }
        if (index.isWithin(newParentId, branchId)) {
            throw new IllegalArgumentException("can't move " + branchId + " under its own subtree " + newParentId);
        }
        int newDepth = index.depthOf(newParentId) + height(branch);
        if (newDepth > maxDepth) {
            throw new IllegalArgumentException("the move would make the tree " + newDepth + " levels deep; the limit is " + maxDepth);
        }

        // The new parent is not inside the moved branch, so its path is the same before and after the removal.
        Group without = rebuild(root, index.pathFromRoot(oldParentId),
                g -> g.withChildren(g.children().stream().filter(c -> !c.id().equals(branchId)).toList()));
        return rebuild(without, index.pathFromRoot(newParentId), g -> {
            List<Branch> children = new ArrayList<>(g.children());
            children.add(branch);
            return g.withChildren(children);
        });
    }

    /** Copies only the groups on {@code path}; every sibling subtree is reused as is. */
    static Group rebuild(Group root, List<String> path, UnaryOperator<Group> change) {
        List<Group> onPath = new ArrayList<>(path.size());
        Group cur = root;
        onPath.add(cur);
        for (int i = 1; i < path.size(); i++) {
            String nextId = path.get(i);
            cur = (Group) cur.children().stream().filter(c -> c.id().equals(nextId)).findFirst().orElseThrow();
            onPath.add(cur);
        }
        Group replaced = change.apply(onPath.getLast());
        for (int i = onPath.size() - 2; i >= 0; i--) {
            Group parent = onPath.get(i);
            String childId = replaced.id();
            Group finalReplaced = replaced;
            replaced = parent.withChildren(parent.children().stream()
                    .map(c -> c.id().equals(childId) ? (Branch) finalReplaced : c)
                    .toList());
        }
        return replaced;
    }

    /** Levels in a subtree, counted without recursion. A store with terminals has height 2. */
    static int height(Node node) {
        int max = 0;
        ArrayDeque<Node> nodes = new ArrayDeque<>(List.of(node));
        ArrayDeque<Integer> levels = new ArrayDeque<>(List.of(1));
        while (!nodes.isEmpty()) {
            Node n = nodes.pop();
            int level = levels.pop();
            max = Math.max(max, level);
            for (Node child : n.children()) {
                nodes.push(child);
                levels.push(level + 1);
            }
        }
        return max;
    }
}
