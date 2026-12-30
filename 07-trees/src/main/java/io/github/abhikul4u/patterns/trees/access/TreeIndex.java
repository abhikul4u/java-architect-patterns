package io.github.abhikul4u.patterns.trees.access;

import io.github.abhikul4u.patterns.trees.model.Node;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Parent links and depths for one version of the tree, built once with an explicit stack.
 *
 * <p>The tree itself only points down (a parent knows its children). Access checks, breadcrumbs and
 * moves need to look up (which region is this terminal in?), so this index answers that in
 * O(depth) instead of searching the whole tree. It belongs to one tree version: after a move, build
 * a new one, or a store keeps the access rules of the region it left.
 */
public final class TreeIndex {

    private final Node root;
    private final Map<String, Node> byId;
    private final Map<String, String> parentOf;
    private final Map<String, Integer> depthOf;

    private TreeIndex(Node root, Map<String, Node> byId, Map<String, String> parentOf, Map<String, Integer> depthOf) {
        this.root = root;
        this.byId = byId;
        this.parentOf = parentOf;
        this.depthOf = depthOf;
    }

    public static TreeIndex of(Node root) {
        Map<String, Node> byId = new HashMap<>();
        Map<String, String> parentOf = new HashMap<>();
        Map<String, Integer> depthOf = new HashMap<>();
        ArrayDeque<Node> stack = new ArrayDeque<>(List.of(root));
        byId.put(root.id(), root);
        depthOf.put(root.id(), 1);
        while (!stack.isEmpty()) {
            Node node = stack.pop();
            int childDepth = depthOf.get(node.id()) + 1;
            for (Node child : node.children()) {
                if (byId.putIfAbsent(child.id(), child) != null) {
                    throw new IllegalStateException("id " + child.id() + " appears twice in the tree");
                }
                parentOf.put(child.id(), node.id());
                depthOf.put(child.id(), childDepth);
                stack.push(child);
            }
        }
        return new TreeIndex(root, Map.copyOf(byId), Map.copyOf(parentOf), Map.copyOf(depthOf));
    }

    public Node root() {
        return root;
    }

    public Optional<Node> find(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public Optional<String> parentOf(String id) {
        return Optional.ofNullable(parentOf.get(id));
    }

    /** 1 for the root. */
    public int depthOf(String id) {
        Integer depth = depthOf.get(id);
        if (depth == null) {
            throw new IllegalArgumentException("no node " + id);
        }
        return depth;
    }

    /** True if {@code id} is {@code ancestorId} itself or anywhere under it. Walks up, never down. */
    public boolean isWithin(String id, String ancestorId) {
        if (!byId.containsKey(id)) {
            return false;                                  // an unknown id is inside nothing, not even itself
        }
        for (String cur = id; cur != null; cur = parentOf.get(cur)) {
            if (cur.equals(ancestorId)) {
                return true;
            }
        }
        return false;
    }

    /** Ids from the root down to {@code id}, both included: the breadcrumb. */
    public List<String> pathFromRoot(String id) {
        if (!byId.containsKey(id)) {
            throw new IllegalArgumentException("no node " + id);
        }
        List<String> path = new ArrayList<>();
        for (String cur = id; cur != null; cur = parentOf.get(cur)) {
            path.add(cur);
        }
        Collections.reverse(path);
        return path;
    }

    public int size() {
        return byId.size();
    }
}
