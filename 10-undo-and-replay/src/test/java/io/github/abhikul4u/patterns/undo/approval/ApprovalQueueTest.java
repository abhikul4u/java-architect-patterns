package io.github.abhikul4u.patterns.undo.approval;

import io.github.abhikul4u.patterns.undo.ledger.Command;
import io.github.abhikul4u.patterns.undo.ledger.LedgerService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApprovalQueueTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-31T05:00:00Z"), ZoneOffset.UTC);
    private final LedgerService ledger = new LedgerService(clock);
    private final ApprovalQueue queue = new ApprovalQueue(ledger, 1_00_000_00, clock); // Rs 1 lakh

    @Test
    void smallCommandsRunAndLargeOnesWaitForASecondPerson() {
        assertThat(queue.submit(new Command.Credit("C-1", "M100001", 5_00_000_00, "settlement", "settlement-job"))).isEqualTo(ApprovalQueue.Outcome.PENDING);
        assertThat(queue.submit(new Command.Credit("C-2", "M100001", 50_000_00, "settlement", "settlement-job"))).isEqualTo(ApprovalQueue.Outcome.APPLIED);
        assertThat(ledger.account("M100001").balancePaise()).isEqualTo(50_000_00);

        queue.approve("C-1", "finance-head");
        assertThat(ledger.account("M100001").balancePaise()).isEqualTo(5_50_000_00);
        assertThat(queue.decisions()).extracting(ApprovalQueue.Decision::decidedBy).containsExactly("finance-head");
    }

    @Test
    void approvalDoesNotBypassTheRules() {
        queue.submit(new Command.Debit("D-1", "M100001", 2_00_000_00, "manual payout", "ops-agent"));
        assertThatThrownBy(() -> queue.approve("D-1", "finance-head")).hasMessage("insufficient available funds");
        assertThat(ledger.account("M100001").balancePaise()).isZero();
        assertThat(ledger.rejections()).hasSize(1);
    }

    @Test
    void everyReversalWaitsWhateverItsSize() {
        queue.submit(new Command.Credit("C-1", "M100001", 100, "settlement", "job"));
        assertThat(queue.submit(new Command.Reverse("R-1", "M100001", "C-1", "duplicate", "ops-agent"))).isEqualTo(ApprovalQueue.Outcome.PENDING);
    }

    @Test
    void nobodyApprovesTheirOwnCommandAndARejectionIsRecorded() {
        queue.submit(new Command.Debit("D-1", "M100001", 2_00_000_00, "manual payout", "ops-agent"));
        assertThatThrownBy(() -> queue.approve("D-1", "ops-agent")).hasMessageContaining("own command");

        queue.reject("D-1", "finance-head", "no supporting document");
        assertThat(queue.pending()).isEmpty();
        assertThat(queue.decisions()).singleElement().satisfies(d -> {
            assertThat(d.approved()).isFalse();
            assertThat(d.note()).isEqualTo("no supporting document");
        });
    }

    @Test
    void aWaitingIdCanNotBeSwappedForADifferentCommand() {
        queue.submit(new Command.Debit("D-1", "M100001", 2_00_000_00, "manual payout", "ops-agent"));
        assertThatThrownBy(() -> queue.submit(new Command.Debit("D-1", "M100001", 9_00_000_00, "manual payout", "ops-agent")))
                .hasMessageContaining("different command");
        assertThat(queue.pending()).singleElement().extracting(c -> ((Command.Debit) c).paise()).isEqualTo(2_00_000_00L);
    }
}
