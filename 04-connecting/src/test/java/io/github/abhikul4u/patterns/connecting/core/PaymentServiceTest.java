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

    @Test
    void payingTheSameOrderTwiceChargesOnce() {
        int[] calls = {0};
        PaymentGateway counting = new PaymentGateway() {
            public String name() { return "counting"; }
            public GatewayResult charge(String paymentId, long amountPaise) {
                calls[0]++;
                return new GatewayResult.Approved("ref-" + calls[0]);
            }
        };
        PaymentService service = new PaymentService(counting, new InMemoryPaymentRepository());
        Payment first = service.pay("ORD-1", 49_900);
        Payment second = service.pay("ORD-1", 49_900);      // double tap, or a client retry
        assertThat(calls[0]).isEqualTo(1);
        assertThat(second).isEqualTo(first);
    }

    @Test
    void aRetryableFailureAllowsANewAttempt() {
        boolean[] down = {true};
        PaymentGateway flaky = new PaymentGateway() {
            public String name() { return "flaky"; }
            public GatewayResult charge(String paymentId, long amountPaise) {
                return down[0] ? new GatewayResult.Unavailable("91") : new GatewayResult.Approved("ok");
            }
        };
        PaymentService service = new PaymentService(flaky, new InMemoryPaymentRepository());
        assertThat(service.pay("ORD-2", 100).status()).isEqualTo(Payment.Status.FAILED_RETRYABLE);
        down[0] = false;
        assertThat(service.pay("ORD-2", 100).status()).isEqualTo(Payment.Status.APPROVED);
    }
}
