package io.github.abhikul4u.patterns.trees.access;

import io.github.abhikul4u.patterns.trees.model.Node;

import java.util.List;

/**
 * Reads a node by id, but only inside the caller's granted subtrees.
 *
 * <p>The check is by position in the tree, never by name or by a client-supplied region code:
 * "terminal T-1007 belongs to region West" is decided by walking up from T-1007 in the current tree.
 * A request for an id outside the scope and a request for an id that doesn't exist get the same
 * answer, so the API can't be used to discover other merchants' terminal ids.
 */
public final class ScopedReader {

    private final TreeIndex index;

    public ScopedReader(TreeIndex index) {
        this.index = index;
    }

    public Node find(Scope scope, String nodeId) {
        return index.find(nodeId)
                .filter(node -> scope.covers(index, nodeId))
                .orElseThrow(() -> new AccessDeniedException(nodeId));
    }

    /** The breadcrumb, cut so it starts at the first node the caller may see. */
    public List<String> breadcrumb(Scope scope, String nodeId) {
        find(scope, nodeId);
        List<String> path = index.pathFromRoot(nodeId);
        int from = 0;
        while (from < path.size() && !scope.covers(index, path.get(from))) {
            from++;
        }
        return List.copyOf(path.subList(from, path.size()));
    }
}
