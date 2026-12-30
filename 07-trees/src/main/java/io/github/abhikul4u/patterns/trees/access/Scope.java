package io.github.abhikul4u.patterns.trees.access;

import java.util.Objects;
import java.util.Set;

/**
 * What one caller may see: the ids of the subtrees they were granted, such as their region.
 * A grant on a node covers everything under it, the same way a policy on a cloud folder or
 * management group flows down to what it contains.
 */
public record Scope(String actor, Set<String> grantedRoots) {

    public Scope {
        Objects.requireNonNull(actor, "actor");
        grantedRoots = Set.copyOf(grantedRoots);
    }

    public boolean covers(TreeIndex index, String nodeId) {
        for (String granted : grantedRoots) {
            if (index.isWithin(nodeId, granted)) {
                return true;
            }
        }
        return false;
    }
}
