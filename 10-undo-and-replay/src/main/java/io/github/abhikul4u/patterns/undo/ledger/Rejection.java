package io.github.abhikul4u.patterns.undo.ledger;

import java.time.Instant;

/** A command that was refused, and why. Kept for the audit trail; never replayed. */
public record Rejection(Instant at, Command command, String reason) {}
