package io.github.abhikul4u.patterns.connecting.core;

import java.util.Optional;

/** An outbound port for persistence. The core doesn't know whether it's PostgreSQL or a map. */
public interface PaymentRepository {
    void save(Payment payment);
    Optional<Payment> find(String paymentId);
}
