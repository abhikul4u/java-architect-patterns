package io.github.abhikul4u.patterns.undo.ledger;

final class Checks {

    private Checks() {}

    static void ids(String commandId, String merchantId, String requestedBy) {
        text(commandId, "commandId");
        text(merchantId, "merchantId");
        text(requestedBy, "requestedBy");
    }

    static void text(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " is required");
    }

    static void positive(long paise) {
        if (paise <= 0) throw new IllegalArgumentException("amount must be positive");
    }
}
