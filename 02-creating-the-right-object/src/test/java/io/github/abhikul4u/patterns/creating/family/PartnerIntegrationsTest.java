package io.github.abhikul4u.patterns.creating.family;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PartnerIntegrationsTest {

    @ParameterizedTest
    @ValueSource(strings = {"sandbox", "live"})
    void everyProductInAFamilyBelongsToTheSameEnvironment(String env) {
        PartnerIntegrations family = PartnerIntegrations.forEnvironment(env);
        assertThat(family.gateway().environment()).isEqualTo(env);
        assertThat(family.refunds().environment()).isEqualTo(env);
        assertThat(family.settlements().environment()).isEqualTo(env);
    }

    @Test
    void sandboxNeverPointsAtLiveEndpoints() {
        PartnerIntegrations sandbox = PartnerIntegrations.forEnvironment("sandbox");
        assertThat(sandbox.gateway().charge("p1", 100)).contains("sandbox.");
        assertThat(sandbox.refunds().refund("p1", 100)).contains("sandbox.");
        assertThat(sandbox.settlements().settlementFileUrl("2026-12-29")).contains("sandbox.");
    }

    @Test
    void unknownEnvironmentFailsFast() {
        assertThatThrownBy(() -> PartnerIntegrations.forEnvironment("prod "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
