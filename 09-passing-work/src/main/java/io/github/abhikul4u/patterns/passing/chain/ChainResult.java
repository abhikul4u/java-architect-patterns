package io.github.abhikul4u.patterns.passing.chain;

import java.util.List;

/**
 * The decision, which check made it, which version of the chain ran, and every step taken.
 * {@code decidedBy} is the name of the check that stopped the payment, or {@link #ALL_PASSED}.
 */
public record ChainResult(String paymentId, Decision decision, String decidedBy,
                          String chainVersion, List<Step> trail) {

    public static final String ALL_PASSED = "(all checks passed)";

    public ChainResult {
        trail = List.copyOf(trail);
    }
}
