package io.github.abhikul4u.patterns.passing.chain;

/**
 * What the risk chain decides. A check may only stop a payment ({@link Stop}); only the
 * chain itself can allow one, after every check has passed. An early "allow" would skip
 * the checks behind it, so the type system does not offer one to a check.
 */
public sealed interface Decision permits Decision.Allow, Decision.Stop {

    /** Every check passed. */
    record Allow() implements Decision {}

    /** A check stopped the payment. */
    sealed interface Stop extends Decision permits Review, Decline {
        String reason();
    }

    /** Hold the payment for a person to look at. */
    record Review(String reason) implements Stop {
        public Review { requireReason(reason); }
    }

    /** Refuse the payment. */
    record Decline(String reason) implements Stop {
        public Decline { requireReason(reason); }
    }

    private static void requireReason(String reason) {
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("a stop needs a reason");
    }
}
