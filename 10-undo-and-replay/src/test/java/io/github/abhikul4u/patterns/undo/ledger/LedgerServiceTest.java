package io.github.abhikul4u.patterns.undo.ledger;

import io.github.abhikul4u.patterns.undo.ledger.Command.Credit;
import io.github.abhikul4u.patterns.undo.ledger.Command.Debit;
import io.github.abhikul4u.patterns.undo.ledger.Command.PlaceHold;
import io.github.abhikul4u.patterns.undo.ledger.Command.ReleaseHold;
import io.github.abhikul4u.patterns.undo.ledger.Command.Reverse;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LedgerServiceTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-31T05:00:00Z"), ZoneOffset.UTC);
    private final LedgerService ledger = new LedgerService(clock);

    private List<Effect> pending() {
        return ledger.pendingEffects().stream().map(OutboxEntry::effect).toList();
    }

    private static Credit credit(String id, long paise) { return new Credit(id, "M100001", paise, "settlement", "settlement-job"); }
    private static Debit payout(String id, long paise) { return new Debit(id, "M100001", paise, "daily payout", "payout-job"); }

    @Test
    void holdsReduceWhatCanBePaidOut() {
        ledger.submit(credit("C-1", 10_000_00));
        ledger.submit(new PlaceHold("H-1", "M100001", "dispute-77", 4_000_00, "chargeback", "risk-ops"));

        assertThatThrownBy(() -> ledger.submit(payout("D-1", 7_000_00))).hasMessage("insufficient available funds");
        ledger.submit(payout("D-2", 6_000_00));

        Account a = ledger.account("M100001");
        assertThat(a.balancePaise()).isEqualTo(4_000_00);
        assertThat(a.availablePaise()).isZero();
        assertThat(pending()).containsExactly(new Effect.PayoutRequested("D-2", "M100001", 6_000_00));
    }

    @Test
    void aRetryWithTheSameIdIsADuplicateNotASecondPayout() {
        ledger.submit(credit("C-1", 10_000_00));
        LedgerService.Result first = ledger.submit(payout("D-1", 3_000_00));
        LedgerService.Result retry = ledger.submit(payout("D-1", 3_000_00));

        assertThat(retry.status()).isEqualTo(LedgerService.Status.DUPLICATE);
        assertThat(retry.sequence()).isEqualTo(first.sequence());
        assertThat(ledger.account("M100001").balancePaise()).isEqualTo(7_000_00);
        assertThat(pending()).hasSize(1);
    }

    @Test
    void anIdReusedForADifferentCommandIsRefusedAndRecorded() {
        ledger.submit(payoutAfterCredit());
        assertThatThrownBy(() -> ledger.submit(payout("D-1", 9_000_00))).hasMessageContaining("reused for a different command");
        assertThat(ledger.rejections()).extracting(Rejection::reason).anyMatch(r -> r.contains("reused"));
    }

    private Debit payoutAfterCredit() {
        ledger.submit(credit("C-1", 10_000_00));
        return payout("D-1", 1_000_00);
    }

    @Test
    void undoIsANewOppositeEntryAndTheOriginalStaysInTheLog() {
        ledger.submit(credit("C-1", 5_000_00));
        ledger.submit(credit("C-2", 2_000_00));
        ledger.submit(new Reverse("R-1", "M100001", "C-2", "settled twice by the bank file", "ops-lead"));

        assertThat(ledger.account("M100001").balancePaise()).isEqualTo(5_000_00);
        assertThat(ledger.logAfter(0)).extracting(l -> l.command().commandId()).containsExactly("C-1", "C-2", "R-1");
    }

    @Test
    void reversalsFollowRules() {
        ledger.submit(credit("C-1", 5_000_00));
        ledger.submit(new Reverse("R-1", "M100001", "C-1", "duplicate", "ops-lead"));

        assertThatThrownBy(() -> ledger.submit(new Reverse("R-2", "M100001", "C-1", "again", "ops-lead"))).hasMessageContaining("already reversed");
        assertThatThrownBy(() -> ledger.submit(new Reverse("R-3", "M100001", "R-1", "undo the undo", "ops-lead"))).hasMessageContaining("a reversal is not reversed");
        assertThatThrownBy(() -> ledger.submit(new Reverse("R-4", "M999999", "C-1", "wrong merchant", "ops-lead"))).hasMessageContaining("another merchant");
        assertThatThrownBy(() -> ledger.submit(new Reverse("R-5", "M100001", "C-404", "missing", "ops-lead"))).hasMessageContaining("nothing to reverse");
    }

    @Test
    void aCreditAlreadyPaidOutCanNotBeReversedSilentlyIntoANegativeBalance() {
        ledger.submit(credit("C-1", 5_000_00));
        ledger.submit(payout("D-1", 5_000_00));
        assertThatThrownBy(() -> ledger.submit(new Reverse("R-1", "M100001", "C-1", "fraud", "ops-lead")))
                .hasMessage("insufficient available funds");
        assertThat(ledger.account("M100001").balancePaise()).isZero();
    }

    @Test
    void holdsCanBeReleasedAndReversalsOfHoldsWorkBothWays() {
        ledger.submit(credit("C-1", 5_000_00));
        ledger.submit(new PlaceHold("H-1", "M100001", "dispute-1", 1_000_00, "chargeback", "risk-ops"));
        ledger.submit(new ReleaseHold("U-1", "M100001", "dispute-1", "risk-ops"));
        ledger.submit(new Reverse("R-1", "M100001", "U-1", "released by mistake", "risk-lead"));
        assertThat(ledger.account("M100001").holds()).containsEntry("dispute-1", 1_000_00L);

        assertThatThrownBy(() -> ledger.submit(new PlaceHold("H-2", "M100001", "dispute-1", 10_00, "again", "risk-ops")))
                .hasMessageContaining("hold");
    }

    @Test
    void aRejectedCommandChangesNothing() {
        ledger.submit(credit("C-1", 5_000_00));
        Books before = ledger.books();
        assertThatThrownBy(() -> ledger.submit(new PlaceHold("H-1", "M100001", "big", 9_000_00, "risk", "risk-ops")));
        assertThat(ledger.books()).isEqualTo(before);
        assertThat(ledger.logAfter(0)).hasSize(1);
    }

    @Test
    void replayingTheLogRebuildsTheBooksWithoutPayingAnyoneAgain() {
        Random random = new Random(10);
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < 20_000; i++) {
            String merchant = "M" + (100_000 + random.nextInt(50));
            String id = "X-" + i;
            Command c = switch (random.nextInt(6)) {
                case 0, 1 -> new Credit(id, merchant, 1 + random.nextInt(50_000_00), "settlement", "job");
                case 2 -> new Debit(id, merchant, 1 + random.nextInt(30_000_00), "payout", "job");
                case 3 -> new PlaceHold(id, merchant, "h" + i, 1 + random.nextInt(10_000_00), "risk", "risk");
                case 4 -> new ReleaseHold(id, merchant, "h" + (i - 1 - random.nextInt(20)), "risk");
                default -> new Reverse(id, merchant, ids.isEmpty() ? "none" : ids.get(random.nextInt(ids.size())), "fix", "ops");
            };
            try {
                ledger.submit(c);
                ids.add(id);
            } catch (CommandRejected expected) {
                // about a third are refused by the rules; they must not appear in the log
            }
        }
        int effectsLive = ledger.pendingEffects().size();
        Books live = ledger.books();

        Books fromScratch = LedgerService.recover(Snapshot.EMPTY, ledger.logAfter(0));
        assertThat(fromScratch).isEqualTo(live);

        // A snapshot taken part way, then only the tail replayed, gives the same books.
        LedgerService second = new LedgerService(clock);
        List<LoggedCommand> all = ledger.logAfter(0);
        Snapshot mid = null;
        for (LoggedCommand logged : all) {
            second.submit(logged.command());
            if (logged.sequence() == all.size() / 2) mid = second.snapshot();
        }
        assertThat(LedgerService.recover(mid, ledger.logAfter(mid.sequence()))).isEqualTo(live);

        assertThat(ledger.pendingEffects()).hasSize(effectsLive); // replay added nothing to send
        assertThat(ledger.rejections()).isNotEmpty();
    }

    @Test
    void anEffectStaysInTheOutboxUntilTheSenderConfirmsIt() {
        ledger.submit(credit("C-1", 10_000_00));
        ledger.submit(payout("D-1", 6_000_00));
        FakeBank bank = new FakeBank();

        // The sender delivers the payout, then crashes before marking it sent.
        OutboxEntry entry = ledger.pendingEffects().get(0);
        bank.pay((Effect.PayoutRequested) entry.effect());
        assertThat(ledger.pendingEffects()).containsExactly(entry);

        // On restart it sends again. The bank recognizes the command id, so the merchant is paid once.
        for (OutboxEntry e : ledger.pendingEffects()) {
            bank.pay((Effect.PayoutRequested) e.effect());
            ledger.markSent(e);
        }
        assertThat(bank.paidPaise).isEqualTo(6_000_00);
        assertThat(ledger.pendingEffects()).isEmpty();
        assertThatThrownBy(() -> ledger.markSent(entry)).hasMessageContaining("not pending");
    }

    /** Stands in for a bank that accepts a payout reference once. */
    static final class FakeBank {
        final Set<String> references = new HashSet<>();
        long paidPaise;

        void pay(Effect.PayoutRequested payout) {
            if (references.add(payout.commandId())) paidPaise += payout.paise();
        }
    }

    @Test
    void anAmountThatWouldOverflowIsRefusedAndChangesNothing() {
        ledger.submit(credit("C-1", Long.MAX_VALUE - 10));
        Books before = ledger.books();
        assertThatThrownBy(() -> ledger.submit(credit("C-2", 11))).hasMessage("amount overflow");
        assertThat(ledger.books()).isEqualTo(before);
        assertThat(ledger.rejections()).extracting(Rejection::reason).containsExactly("amount overflow");
    }

    @Test
    void aRefusedCommandCanSucceedWhenRetriedLater() {
        assertThatThrownBy(() -> ledger.submit(payout("D-1", 1_000_00))).hasMessage("insufficient available funds");
        ledger.submit(credit("C-1", 5_000_00));
        assertThat(ledger.submit(payout("D-1", 1_000_00)).status()).isEqualTo(LedgerService.Status.APPLIED);
    }

    @Test
    void aGapInTheLogStopsRecovery() {
        ledger.submit(credit("C-1", 100));
        ledger.submit(credit("C-2", 100));
        ledger.submit(credit("C-3", 100));
        List<LoggedCommand> withGap = List.of(ledger.logAfter(0).get(0), ledger.logAfter(0).get(2));
        assertThatThrownBy(() -> LedgerService.recover(Snapshot.EMPTY, withGap)).hasMessageContaining("log gap: expected 2, found 3");
    }

    @Test
    void aSnapshotCanNotBeChangedAfterItWasTaken() {
        ledger.submit(credit("C-1", 100));
        Snapshot snapshot = ledger.snapshot();
        snapshot.restore().balances.put("M100001", 999L);
        ledger.submit(credit("C-2", 100));
        assertThat(snapshot.restore().account("M100001").balancePaise()).isEqualTo(100);
    }

    @Test
    void concurrentCommandsAreAppliedOneAtATimeWithNoGaps() throws Exception {
        Thread[] threads = new Thread[8];
        for (int t = 0; t < threads.length; t++) {
            int thread = t;
            threads[t] = Thread.ofVirtual().start(() -> {
                for (int i = 0; i < 500; i++) {
                    ledger.submit(credit("C-" + thread + "-" + i, 1_00));
                    ledger.submit(credit("C-" + thread + "-" + i, 1_00)); // a retry
                }
            });
        }
        for (Thread thread : threads) thread.join();
        assertThat(ledger.account("M100001").balancePaise()).isEqualTo(4_000 * 1_00L);
        List<LoggedCommand> log = ledger.logAfter(0);
        assertThat(log).hasSize(4_000);
        for (int i = 0; i < log.size(); i++) assertThat(log.get(i).sequence()).isEqualTo(i + 1L);
    }
}
