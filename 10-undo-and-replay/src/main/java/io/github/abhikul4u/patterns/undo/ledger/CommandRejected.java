package io.github.abhikul4u.patterns.undo.ledger;

/** The command broke a business rule. Nothing was changed. */
public final class CommandRejected extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CommandRejected(String reason) {
        super(reason);
    }
}
