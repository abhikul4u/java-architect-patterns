package io.github.abhikul4u.patterns.undo.ledger;

/**
 * An instruction to the merchant ledger, written down as data. Because a command is a
 * value, it can be validated, queued, approved, logged, retried with the same id, and
 * replayed later to rebuild the books. There is no "undo" method: money that has moved
 * is reversed by a new command, never by deleting the old one.
 */
public sealed interface Command permits Command.Credit, Command.Debit, Command.PlaceHold,
        Command.ReleaseHold, Command.Reverse {

    /** Chosen by the caller and reused on every retry: the idempotency key. */
    String commandId();

    String merchantId();

    /** The authenticated user or system that asked for it. */
    String requestedBy();

    /** Money settled to the merchant. */
    record Credit(String commandId, String merchantId, long paise, String reason, String requestedBy) implements Command {
        public Credit { Checks.ids(commandId, merchantId, requestedBy); Checks.positive(paise); Checks.text(reason, "reason"); }
    }

    /** A payout to the merchant's bank. Applying it asks for the payout as a side effect. */
    record Debit(String commandId, String merchantId, long paise, String reason, String requestedBy) implements Command {
        public Debit { Checks.ids(commandId, merchantId, requestedBy); Checks.positive(paise); Checks.text(reason, "reason"); }
    }

    /** Sets money aside, for a dispute or a risk review, so it can't be paid out. */
    record PlaceHold(String commandId, String merchantId, String holdId, long paise, String reason, String requestedBy) implements Command {
        public PlaceHold { Checks.ids(commandId, merchantId, requestedBy); Checks.text(holdId, "holdId"); Checks.positive(paise); Checks.text(reason, "reason"); }
    }

    /** Ends a hold. */
    record ReleaseHold(String commandId, String merchantId, String holdId, String requestedBy) implements Command {
        public ReleaseHold { Checks.ids(commandId, merchantId, requestedBy); Checks.text(holdId, "holdId"); }
    }

    /** Undoes the effect of an earlier command with a new, opposite entry. */
    record Reverse(String commandId, String merchantId, String reversesCommandId, String reason, String requestedBy) implements Command {
        public Reverse { Checks.ids(commandId, merchantId, requestedBy); Checks.text(reversesCommandId, "reversesCommandId"); Checks.text(reason, "reason"); }
    }
}
