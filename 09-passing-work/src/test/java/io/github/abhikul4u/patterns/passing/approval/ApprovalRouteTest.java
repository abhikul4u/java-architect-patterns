package io.github.abhikul4u.patterns.passing.approval;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApprovalRouteTest {

    // Rs 2,000 / Rs 50,000 / Rs 5,00,000, in paise.
    private static final Instant NOW = Instant.parse("2026-12-30T09:00:00Z");
    private final ApprovalRoute route = ApprovalRoute.of(List.of(
            new Approver("support-agent", 2_000_00),
            new Approver("ops-lead", 50_000_00),
            new Approver("finance-head", 5_00_000_00)), Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void eachAmountGoesToTheLowestLevelThatMayApproveIt() {
        assertThat(route.route(2_000_00).role()).isEqualTo("support-agent");
        assertThat(route.route(2_000_01).role()).isEqualTo("ops-lead");
        assertThat(route.route(5_00_000_00).role()).isEqualTo("finance-head");
    }

    @Test
    void anAmountAboveTheTopLevelIsRefusedNotApproved() {
        assertThatThrownBy(() -> route.route(5_00_000_01)).isInstanceOf(NoApproverException.class);
    }

    @Test
    void aHigherRoleMayApproveALowerAmountButNotTheOtherWayRound() {
        Refund small = new Refund("R-1", "P-1", "agent-7", 1_500_00);
        Refund large = new Refund("R-2", "P-2", "agent-7", 40_000_00);

        ApprovalRecord record = route.approve(small, "lead-2", "ops-lead");
        assertThat(record.requiredRole()).isEqualTo("support-agent");
        assertThat(record.approverRole()).isEqualTo("ops-lead");
        assertThat(record.approvedAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> route.approve(large, "agent-3", "support-agent")).hasMessageContaining("needs ops-lead");
    }

    @Test
    void nobodyApprovesTheirOwnRefund() {
        Refund refund = new Refund("R-3", "P-3", "lead-2", 10_000_00);
        assertThatThrownBy(() -> route.approve(refund, "lead-2", "ops-lead")).hasMessageContaining("own refund");
    }

    @Test
    void aRouteWithFallingLimitsOrUnknownRolesIsRefused() {
        assertThatThrownBy(() -> ApprovalRoute.of(List.of(new Approver("a", 100), new Approver("b", 100)), Clock.systemUTC()))
                .hasMessageContaining("limits must rise");
        assertThatThrownBy(() -> route.approve(new Refund("R-4", "P-4", "x", 100), "y", "intern"))
                .hasMessageContaining("unknown role");
    }
}
