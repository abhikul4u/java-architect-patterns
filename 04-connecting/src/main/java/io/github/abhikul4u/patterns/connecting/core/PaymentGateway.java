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
        record Declined(String reason) implements GatewayResult { }
        record Unavailable(String reason) implements GatewayResult { }
    }
}
