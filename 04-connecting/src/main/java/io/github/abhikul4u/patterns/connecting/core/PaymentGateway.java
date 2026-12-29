package io.github.abhikul4u.patterns.connecting.core;

/**
 * An outbound port: what the domain needs from "some bank", in the domain's own words.
 *
 * <p>The domain owns this interface. Each bank gets an adapter that implements it. The direction of
 * the dependency is the point: adapters depend on the core, never the other way round.
 */
public interface PaymentGateway {

    /** A stable name for routing and logs, such as "bank-a". */
    String name();

    GatewayResult charge(String paymentId, long amountPaise);

    /** Every bank's answer, translated into three outcomes the domain understands. */
    sealed interface GatewayResult {
        record Approved(String bankReference) implements GatewayResult { }
        /** Our own reason, the same for every bank; the bank's text is kept only for diagnostics. */
        record Declined(DeclineReason reason, String bankDetail) implements GatewayResult { }
        record Unavailable(String reason) implements GatewayResult { }
    }

    /**
     * Decline reasons in the domain's words. Customer messages, analytics and routing decisions use
     * these, so "insufficient funds" means the same thing whichever bank said it.
     */
    enum DeclineReason { INSUFFICIENT_FUNDS, LIMIT_EXCEEDED, DO_NOT_HONOR, INVALID_REQUEST, OTHER }
}
