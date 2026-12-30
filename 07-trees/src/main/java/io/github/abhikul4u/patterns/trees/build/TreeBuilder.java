package io.github.abhikul4u.patterns.trees.build;

import io.github.abhikul4u.patterns.trees.build.NodeRow.Kind;
import io.github.abhikul4u.patterns.trees.model.Branch;
import io.github.abhikul4u.patterns.trees.model.Group;
import io.github.abhikul4u.patterns.trees.model.Node;
import io.github.abhikul4u.patterns.trees.model.Store;
import io.github.abhikul4u.patterns.trees.model.Terminal;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the immutable tree from database rows, and refuses rows that don't form a valid tree.
 *
 * <p>The database can only promise that each row has at most one parent. It can't promise one root,
 * no cycles, no orphans, the right kind under the right kind, or a sane depth. A hand-edited row or
 * a bad migration breaks those, and a broken tree breaks every report, fee and access check built on
 * it. So all of them are checked here, in one pass, before any tree exists.
 *
 * <p>No recursion anywhere: the depth limit is enforced while walking, so even a corrupted chain a
 * million rows long can't overflow the stack.
 */
public final class TreeBuilder {

    private final int maxDepth;
    private final int maxNodes;

    public TreeBuilder(int maxDepth, int maxNodes) {
        if (maxDepth < 1 || maxNodes < 1) {
            throw new IllegalArgumentException("limits must be positive");
        }
        this.maxDepth = maxDepth;
        this.maxNodes = maxNodes;
    }

    public Group build(List<NodeRow> rows) {
        List<String> problems = new ArrayList<>();
        if (rows.size() > maxNodes) {
            throw new TreeValidationException(List.of(rows.size() + " rows is over the limit of " + maxNodes));
        }

        // 1. Index rows by id; find the root; group children by parent.
        Map<String, NodeRow> byId = new LinkedHashMap<>();
        Map<String, List<NodeRow>> childrenOf = new HashMap<>();
        NodeRow root = null;
        for (NodeRow row : rows) {
            if (row.id() == null || row.id().isBlank()) {
                problems.add("a row has no id");
                continue;
            }
            if (byId.putIfAbsent(row.id(), row) != null) {
                problems.add("duplicate id " + row.id());
                continue;
            }
            if (row.kind() == null) {
                problems.add(row.id() + " has no kind");
            }
            if (row.name() == null || row.name().isBlank()) {
                problems.add(row.id() + " has no name");
            }
            if (row.parentId() == null) {
                if (root != null) {
                    problems.add("two roots: " + root.id() + " and " + row.id());
                } else {
                    root = row;
                }
            } else {
                childrenOf.computeIfAbsent(row.parentId(), k -> new ArrayList<>()).add(row);
            }
        }
        if (root == null) {
            problems.add("no root row (a row with no parent)");
        } else if (root.kind() != null && root.kind() != Kind.GROUP) {
            problems.add("root " + root.id() + " must be a group");
        }

        // 2. Per-row checks: parent exists, kind is allowed under the parent's kind, numbers are sane.
        for (NodeRow row : byId.values()) {
            if (row.parentId() == null) {
                continue;
            }
            NodeRow parent = byId.get(row.parentId());
            if (parent == null) {
                problems.add(row.id() + " points to missing parent " + row.parentId());
            } else if (parent.kind() != null && row.kind() != null && !allowedUnder(parent.kind(), row.kind())) {
                problems.add(row.kind() + " " + row.id() + " can't sit under " + parent.kind() + " " + parent.id());
            }
            if (row.kind() == Kind.TERMINAL && (row.settledPaise() < 0 || row.payments() < 0)) {
                problems.add("terminal " + row.id() + " has negative totals");
            }
            if (row.kind() == Kind.STORE && (row.city() == null || row.city().isBlank())) {
                problems.add("store " + row.id() + " has no city");
            }
        }
        if (!problems.isEmpty() || root == null) {
            throw new TreeValidationException(problems);
        }

        // 3. Walk down from the root with an explicit stack. Every row must be reached exactly once:
        //    a row that isn't reached is in a cycle or under one, which an adjacency list allows.
        List<NodeRow> postOrder = new ArrayList<>(byId.size());
        ArrayDeque<NodeRow> stack = new ArrayDeque<>();
        ArrayDeque<Integer> depths = new ArrayDeque<>();
        Map<String, Boolean> expanded = new HashMap<>();
        stack.push(root);
        depths.push(1);
        while (!stack.isEmpty()) {
            NodeRow row = stack.peek();
            int depth = depths.peek();
            if (expanded.putIfAbsent(row.id(), Boolean.TRUE) == null) {
                if (depth > maxDepth) {
                    throw new TreeValidationException(List.of(
                            row.id() + " is " + depth + " levels deep; the limit is " + maxDepth));
                }
                List<NodeRow> kids = childrenOf.getOrDefault(row.id(), List.of());
                for (int i = kids.size() - 1; i >= 0; i--) {
                    stack.push(kids.get(i));
                    depths.push(depth + 1);
                }
            } else {
                stack.pop();
                depths.pop();
                postOrder.add(row);       // children are always finished before their parent
            }
        }
        if (postOrder.size() != byId.size()) {
            List<String> unreached = byId.keySet().stream()
                    .filter(id -> !expanded.containsKey(id)).sorted().limit(10).toList();
            throw new TreeValidationException(List.of((byId.size() - postOrder.size())
                    + " row(s) not reachable from the root, so they are in a cycle or hang under one: " + unreached));
        }

        // 4. Build bottom up, from the post-order list, so every child exists before its parent.
        Map<String, Node> built = new HashMap<>();
        for (NodeRow row : postOrder) {
            List<NodeRow> kids = childrenOf.getOrDefault(row.id(), List.of());
            Node node = switch (row.kind()) {
                case TERMINAL -> new Terminal(row.id(), row.name(), row.settledPaise(), row.payments(), row.active());
                case STORE -> new Store(row.id(), row.name(), row.city(),
                        kids.stream().map(k -> (Terminal) built.remove(k.id())).toList());
                case GROUP -> new Group(row.id(), row.name(),
                        kids.stream().map(k -> (Branch) built.remove(k.id())).toList());
            };
            built.put(row.id(), node);
        }
        return (Group) built.get(root.id());
    }

    private static boolean allowedUnder(Kind parent, Kind child) {
        return switch (parent) {
            case GROUP -> child == Kind.GROUP || child == Kind.STORE;
            case STORE -> child == Kind.TERMINAL;
            case TERMINAL -> false;
        };
    }
}
