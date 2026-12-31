package io.github.abhikul4u.patterns.undo.ledger;

/** Something the outside world must do because a command was applied. Never done during replay. */
public sealed interface Effect permits Effect.PayoutRequested {

    record PayoutRequested(String commandId, String merchantId, long paise) implements Effect {}
}
