package io.github.abhikul4u.patterns.creating.factory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentProcessorsTest {

    @ParameterizedTest
    @EnumSource(PaymentMethod.class)
    void everyMethodHasAProcessorOfTheRightKind(PaymentMethod method) {
        PaymentProcessor processor = PaymentProcessors.forMethod(method);
        assertThat(processor.method()).isEqualTo(method);
        assertThat(PaymentProcessors.describe(processor)).isNotBlank();
    }

    @Test
    void feesFollowEachMethodsRule() {
        assertThat(PaymentProcessors.forMethod(PaymentMethod.UPI).feePaise(1_00_000)).isZero();
        assertThat(PaymentProcessors.forMethod(PaymentMethod.CARD).feePaise(1_00_000)).isEqualTo(1_800);
        assertThat(PaymentProcessors.forMethod(PaymentMethod.NET_BANKING).feePaise(1_00_000)).isEqualTo(1_000);
        assertThat(PaymentProcessors.forMethod(PaymentMethod.WALLET).feePaise(1_00_00_000)).isEqualTo(5_000); // capped
    }

    @Test
    void invalidConfigurationFailsWhenTheProcessorIsCreated() {
        assertThatThrownBy(() -> new PaymentProcessor.Card(5_000)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void registryRefusesToStartWithAGap() {
        Map<PaymentMethod, Supplier<PaymentProcessor>> incomplete = new EnumMap<>(PaymentMethod.class);
        incomplete.put(PaymentMethod.UPI, PaymentProcessor.Upi::new);
        assertThatThrownBy(() -> new PaymentProcessors.Registry(incomplete))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CARD");
    }

    @Test
    void completeRegistryCreatesProcessors() {
        Map<PaymentMethod, Supplier<PaymentProcessor>> all = new EnumMap<>(PaymentMethod.class);
        for (PaymentMethod m : PaymentMethod.values()) {
            all.put(m, () -> PaymentProcessors.forMethod(m));
        }
        PaymentProcessors.Registry registry = new PaymentProcessors.Registry(all);
        assertThat(registry.create(PaymentMethod.WALLET)).isInstanceOf(PaymentProcessor.Wallet.class);
    }
}
