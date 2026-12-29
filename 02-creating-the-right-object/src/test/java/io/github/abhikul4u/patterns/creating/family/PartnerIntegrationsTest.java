package io.github.abhikul4u.patterns.creating.family;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PartnerIntegrationsTest {

    @ParameterizedTest
    @EnumSource(Environment.class)
    void everyProductInAFamilyBelongsToTheSameEnvironment(Environment env) {
        PartnerIntegrations family = PartnerIntegrations.forEnvironment(env);
        assertThat(family.gateway().environment()).isEqualTo(env);
        assertThat(family.refunds().environment()).isEqualTo(env);
        assertThat(family.settlements().environment()).isEqualTo(env);
    }

    @Test
    void sandboxIdsAndEndpointsNeverLookLive() {
        PartnerIntegrations sandbox = PartnerIntegrations.forEnvironment(Environment.SANDBOX);
        String paymentId = sandbox.gateway().charge("ORD-1", 100);
        assertThat(paymentId).startsWith("sbx_");
        assertThat(sandbox.refunds().refund(paymentId, 100)).contains("sandbox.");
        assertThat(sandbox.settlements().settlementFileUrl("2026-12-29")).contains("sandbox.");
    }

    @Test
    void aLiveRefundRefusesASandboxPaymentEvenFromAnotherFamily() {
        // The factory can't stop data crossing over; the id prefix check can.
        String sandboxPayment = PartnerIntegrations.forEnvironment(Environment.SANDBOX).gateway().charge("ORD-1", 100);
        PartnerIntegrations.RefundService liveRefunds = PartnerIntegrations.forEnvironment(Environment.LIVE).refunds();
        assertThatThrownBy(() -> liveRefunds.refund(sandboxPayment, 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("another environment");
    }

    @ParameterizedTest
    @ValueSource(strings = {"prod", "Live", "live ", ""})
    void configurationIsParsedStrictly(String value) {
        assertThatThrownBy(() -> Environment.parse(value)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void missingConfigurationFailsWithAClearMessage() {
        assertThatThrownBy(() -> Environment.parse(null)).hasMessageContaining("not configured");
    }
}
