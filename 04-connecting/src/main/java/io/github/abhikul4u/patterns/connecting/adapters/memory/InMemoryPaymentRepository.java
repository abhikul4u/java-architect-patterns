package io.github.abhikul4u.patterns.connecting.adapters.memory;

import io.github.abhikul4u.patterns.connecting.core.Payment;
import io.github.abhikul4u.patterns.connecting.core.PaymentRepository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** A driven adapter for tests and local runs. A JDBC adapter would implement the same port. */
public final class InMemoryPaymentRepository implements PaymentRepository {

    private final Map<String, Payment> byId = new ConcurrentHashMap<>();

    @Override
    public void save(Payment payment) {
        byId.put(payment.paymentId(), payment);
    }

    @Override
    public Optional<Payment> find(String paymentId) {
        return Optional.ofNullable(byId.get(paymentId));
    }
}
