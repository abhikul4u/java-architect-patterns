package io.github.abhikul4u.patterns.connecting.core;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * An inbound port's implementation: the use case "take a payment".
 *
 * <p>It depends only on ports, so it can be tested with in-memory adapters in milliseconds and
 * moved to another framework, queue or cloud without changing a line.
 *
 * <p>Paying is idempotent per order: if the order already has an approved or pending payment, the
 * existing one is returned and the bank is not called again. A double tap, a client retry or a
 * facade called twice can't charge the customer twice. Post 20 covers idempotency in depth.
 */
public final class PaymentService {

    private final PaymentGateway gateway;
    private final PaymentRepository repository;
    private final AtomicLong sequence = new AtomicLong();

    public PaymentService(PaymentGateway gateway, PaymentRepository repository) {
        this.gateway = Objects.requireNonNull(gateway, "gateway");
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public Payment pay(String orderId, long amountPaise) {
        var previous = repository.latestForOrder(orderId);
        if (previous.isPresent() && (previous.get().status() == Payment.Status.APPROVED
                || previous.get().status() == Payment.Status.PENDING)) {
            return previous.get();
        }
        Payment pending = new Payment("pay_" + sequence.incrementAndGet(), orderId, amountPaise,
                Payment.Status.PENDING, null);
        repository.save(pending);
        Payment done = switch (gateway.charge(pending.paymentId(), amountPaise)) {
            case PaymentGateway.GatewayResult.Approved a -> pending.withOutcome(Payment.Status.APPROVED, a.bankReference());
            case PaymentGateway.GatewayResult.Declined d -> pending.withOutcome(Payment.Status.DECLINED, null);
            case PaymentGateway.GatewayResult.Unavailable u -> pending.withOutcome(Payment.Status.FAILED_RETRYABLE, null);
        };
        repository.save(done);
        return done;
    }
}
