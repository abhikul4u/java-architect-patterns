package io.github.abhikul4u.patterns.trees.access;

/** Thrown both for "not yours" and "doesn't exist", so callers can't probe which ids exist. */
public final class AccessDeniedException extends RuntimeException {

    public AccessDeniedException(String nodeId) {
        super("no access to node " + nodeId);
    }
}
