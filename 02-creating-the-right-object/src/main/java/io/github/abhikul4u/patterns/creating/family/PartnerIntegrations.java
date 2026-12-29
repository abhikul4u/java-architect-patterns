package io.github.abhikul4u.patterns.creating.family;

/**
 * Abstract Factory: creates a family of objects that must be used together.
 *
 * <p>Business need: the platform talks to its acquiring bank in two modes. In sandbox it uses the
 * bank's test endpoints and test keys; in live mode, the real ones. Mixing them is the expensive
 * mistake: a live refund issued against a sandbox payment, or a sandbox settlement file treated as
 * real money. One factory per mode makes a mixed family impossible to build by accident.
 */
public interface PartnerIntegrations {

    PaymentGateway gateway();

    RefundService refunds();

    SettlementReader settlements();

    /** The environment this whole family belongs to. Every product carries it. */
    String environment();

    interface PaymentGateway { String environment(); String charge(String paymentId, long amountPaise); }

    interface RefundService { String environment(); String refund(String paymentId, long amountPaise); }

    interface SettlementReader { String environment(); String settlementFileUrl(String date); }

    /** Chooses the family once, from configuration, at startup. */
    static PartnerIntegrations forEnvironment(String environment) {
        return switch (environment) {
            case "sandbox" -> new SandboxIntegrations();
            case "live" -> new LiveIntegrations();
            default -> throw new IllegalArgumentException("Unknown environment: " + environment);
        };
    }
}
