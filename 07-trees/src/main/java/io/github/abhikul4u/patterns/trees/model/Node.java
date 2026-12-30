package io.github.abhikul4u.patterns.trees.model;

import java.util.List;

/**
 * Any node in a merchant hierarchy: a group (an enterprise or a region), a store, or a terminal.
 *
 * <p>Composite: every node answers the same questions, whether it is a single terminal or a chain of
 * five thousand stores, so callers never need to know which one they hold.
 *
 * <p>The hierarchy is sealed, and the shape rules live in the types, not in comments:
 * a {@link Group} holds only {@link Branch}es (groups and stores), and a {@link Store} holds only
 * {@link Terminal}s. A terminal directly under a region does not compile.
 */
public sealed interface Node permits Branch, Terminal {

    String id();

    String name();

    /** Direct children, in order. Empty for a terminal. Never null, never modifiable. */
    List<? extends Node> children();

    /** Composite operation: total settled amount for this node and everything under it, in paise. */
    long settledPaise();

    /** Classic Visitor entry point, kept to compare with pattern matching (see {@code ops}). */
    <R> R accept(NodeVisitor<R> visitor);
}
