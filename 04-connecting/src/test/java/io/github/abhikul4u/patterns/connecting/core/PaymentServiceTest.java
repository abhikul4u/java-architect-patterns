package io.github.abhikul4u.patterns.connecting.core;

import io.github.abhikul4u.patterns.connecting.adapters.memory.InMemoryPaymentRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentServiceTest {

    /** The domain is tested with a fake gateway: no bank, no network, no framework. */
    @Test
    void theUseCaseRunsWithoutAnyInfrastructure() {
        PaymentGateway alwaysDown = new PaymentGateway() {
            public String name() { return "fake"; }
            public GatewayResult charge(String paymentId, long amountPaise) {
                return new GatewayResult.Unavailable("test");
            }
        };
        InMemoryPaymentRepository repository = new InMemoryPaymentRepository();
        Payment payment = new PaymentService(alwaysDown, repository).pay("ORD-1", 49_900);
        assertThat(payment.status()).isEqualTo(Payment.Status.FAILED_RETRYABLE);
        assertThat(repository.find(payment.paymentId())).contains(payment);
    }
}
