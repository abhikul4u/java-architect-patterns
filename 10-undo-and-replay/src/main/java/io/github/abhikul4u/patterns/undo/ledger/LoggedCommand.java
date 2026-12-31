package io.github.abhikul4u.patterns.undo.ledger;

import java.time.Instant;

/** One applied command in the log: its position, when it was applied, and the command itself. */
public record LoggedCommand(long sequence, Instant appliedAt, Command command) {}
