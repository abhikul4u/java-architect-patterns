package io.github.abhikul4u.patterns.creating.builder;

import io.github.abhikul4u.patterns.creating.factory.PaymentMethod;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BuilderTest {

    private PaymentRequest.Builder valid() {
        return PaymentRequest.builder().merchantId("MH-12345678").amountPaise(49_900).method(PaymentMethod.UPI);
    }

    @Test
    void validRequestUsesDefaultsAndOptionalsAreEmpty() {
        PaymentRequest request = valid().build();
        assertThat(request.currency()).isEqualTo("INR");
        assertThat(request.customerEmail()).isEmpty();
        assertThat(request.metadata()).isEmpty();
    }

    @Test
    void buildReportsEveryProblemAtOnce() {
        assertThatThrownBy(() -> PaymentRequest.builder().merchantId("bad").currency("rupees").build())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("merchantId")
                .hasMessageContaining("amountPaise is required")
                .hasMessageContaining("currency")
                .hasMessageContaining("method");
    }

    @Test
    void zeroIsNotTheSameAsMissing() {
        assertThatThrownBy(() -> valid().amountPaise(0).build()).hasMessageContaining("amountPaise must be");
    }

    @Test
    void theProductIsImmutableEvenIfTheBuilderIsReused() {
        PaymentRequest.Builder builder = valid().metadata("orderId", "ORD-1");
        PaymentRequest first = builder.build();
        builder.metadata("orderId", "ORD-2");
        assertThat(first.metadata()).containsEntry("orderId", "ORD-1");
        assertThatThrownBy(() -> first.metadata().put("x", "y")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void toBuilderMakesASafeVariant() {
        PaymentRequest original = valid().notes("first try").build();
        PaymentRequest retry = original.toBuilder().idempotencyKey("idem-1").build();
        assertThat(retry.notes()).contains("first try");
        assertThat(retry.idempotencyKey()).contains("idem-1");
        assertThat(original.idempotencyKey()).isEmpty();
    }

    @Test
    void recordValidatesOnEveryPathAndWitherReturnsNewValue() {
        assertThatThrownBy(() -> new Refund("p1", 0, "duplicate")).isInstanceOf(IllegalArgumentException.class);
        Refund refund = new Refund("p1", 500, "  duplicate charge ");
        assertThat(refund.reason()).isEqualTo("duplicate charge");
        assertThat(refund.withAmountPaise(300)).isNotSameAs(refund).extracting(Refund::amountPaise).isEqualTo(300L);
    }

    @Test
    void stepBuilderEnforcesOrderAndBusinessRules() {
        Payout neft = Payout.toMerchant("MH-12345678").amountPaise(1_500_00).viaNeft().reference("Dec settlement").build();
        assertThat(neft.rail()).isEqualTo(Payout.Rail.NEFT);
        assertThatThrownBy(() -> Payout.toMerchant("MH-12345678").amountPaise(1_500_00).viaRtgs().build())
                .hasMessageContaining("RTGS");
    }
}
