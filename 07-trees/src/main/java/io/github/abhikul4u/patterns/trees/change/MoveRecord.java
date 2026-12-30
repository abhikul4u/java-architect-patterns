package io.github.abhikul4u.patterns.trees.change;

import java.time.Instant;

/**
 * Audit entry for a structural change: who moved what, from where, to where, and which tree version
 * it produced. Fees and access are computed from the tree, so "why did this store's fee change on
 * the 14th?" is answered by these entries.
 */
public record MoveRecord(long version, Instant at, String actor, String nodeId, String fromParentId, String toParentId) {
}
