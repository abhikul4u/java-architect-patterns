package io.github.abhikul4u.patterns.undo.ledger;

/** A side effect waiting to be sent, with the log sequence of the command that caused it. */
public record OutboxEntry(long sequence, Effect effect) {}
