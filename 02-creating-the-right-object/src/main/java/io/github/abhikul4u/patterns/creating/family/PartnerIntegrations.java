package io.github.abhikul4u.patterns.creating.family;

/**
 * Abstract Factory: creates a family of objects that must be used together.
 *
 * <p>Business need: the platform talks to its acquiring bank in two modes. In sandbox it uses the
 * bank's test endpoints and test keys; in live mode, the real ones. Mixing them is the expensive
 * mistake: a live refund issued against a sandbox payment, or a sandbox settlement file treated as
 * real money.
 *
 * <p>Two layers of protection, because the factory alone is not enough:
 * <ol>
 *   <li>The application creates exactly one family at startup (one bean, one environment), so
 *       every service it injects comes from the same family.</li>
 *   <li>Every id carries its environment's prefix, and each service refuses ids from the other
 *       environment. That catches what the factory can't: data that crossed over, such as a
 *       sandbox payment id pasted into a live refund screen.</li>
 * </ol>
 */
public interface PartnerIntegrations {

    PaymentGateway gateway();

    RefundService refunds();

    SettlementReader settlements();

    /** The environment this whole family belongs to. Every product carries it. */
    Environment environment();

    interface PaymentGateway {
        Environment environment();
        /** Returns the new payment id, prefixed with the environment. */
        String charge(String orderId, long amountPaise);
    }

    interface RefundService {
        Environment environment();
        String refund(String paymentId, long amountPaise);
    }

    interface SettlementReader {
        Environment environment();
        String settlementFileUrl(String date);
    }

    /** Chooses the family once, at startup. */
    static PartnerIntegrations forEnvironment(Environment environment) {
        return switch (environment) {
            case SANDBOX -> new SandboxIntegrations();
            case LIVE -> new LiveIntegrations();
        };
    }
}
