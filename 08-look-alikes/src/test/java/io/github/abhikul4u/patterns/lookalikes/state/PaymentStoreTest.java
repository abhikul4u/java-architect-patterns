package io.github.abhikul4u.patterns.lookalikes.state;

import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Authorize;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Capture;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Refund;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Captured;
import io.github.abhikul4u.patterns.lookalikes.state.TransitionRecord.Outcome;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentStoreTest {

    private final PaymentStore store = new PaymentStore(Clock.fixed(Instant.parse("2026-12-30T09:00:00Z"), ZoneOffset.UTC));

    private void captured(String id, long paise) {
        store.create(id, paise);
        store.apply(id, "e-auth", new Authorize("A1"), "bank");
        store.apply(id, "e-cap", new Capture(paise), "merchant");
    }

    @Test
    void theSameEventDeliveredTwiceIsAppliedOnce() {
        captured("P-1", 1_000_00);
        PaymentStore.Result first = store.apply("P-1", "e-ref-1", new Refund(400_00), "merchant");
        PaymentStore.Result again = store.apply("P-1", "e-ref-1", new Refund(400_00), "merchant");

        assertThat(first.outcome()).isEqualTo(Outcome.APPLIED);
        assertThat(again.outcome()).isEqualTo(Outcome.DUPLICATE);
        assertThat(store.state("P-1")).isEqualTo(new Captured(1_000_00, 400_00));
    }

    @Test
    void twoRefundsRacingForTheSameMoneyCantBothWin() throws InterruptedException {
        for (int round = 0; round < 200; round++) {
            String id = "P-race-" + round;
            captured(id, 1_000_00);
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger applied = new AtomicInteger();
            AtomicInteger refused = new AtomicInteger();
            List<Thread> threads = new ArrayList<>();
            for (int t = 0; t < 2; t++) {
                String eventId = "e-ref-" + t;
                threads.add(Thread.ofVirtual().start(() -> {
                    try {
                        start.await();
                        store.apply(id, eventId, new Refund(600_00), "support");
                        applied.incrementAndGet();
                    } catch (IllegalTransitionException e) {
                        refused.incrementAndGet();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }));
            }
            start.countDown();
            for (Thread t : threads) {
                t.join();
            }
            assertThat(applied.get()).as("round %d", round).isEqualTo(1);
            assertThat(refused.get()).isEqualTo(1);
            assertThat(store.state(id)).isEqualTo(new Captured(1_000_00, 600_00));
        }
    }

    @Test
    void everyAttemptIsAuditedIncludingRefusedOnes() {
        captured("P-2", 1_000_00);
        store.apply("P-2", "e-ref-1", new Refund(1_000_00), "support");
        assertThatThrownBy(() -> store.apply("P-2", "e-ref-2", new Refund(1), "support"))
                .isInstanceOf(IllegalTransitionException.class);
        store.apply("P-2", "e-ref-1", new Refund(1_000_00), "support");

        assertThat(store.audit("P-2")).extracting(TransitionRecord::version, TransitionRecord::event,
                TransitionRecord::from, TransitionRecord::to, TransitionRecord::outcome).containsExactly(
                org.assertj.core.groups.Tuple.tuple(1L, "CREATE", "NONE", "CREATED", Outcome.APPLIED),
                org.assertj.core.groups.Tuple.tuple(2L, "AUTHORIZE", "CREATED", "AUTHORIZED", Outcome.APPLIED),
                org.assertj.core.groups.Tuple.tuple(3L, "CAPTURE", "AUTHORIZED", "CAPTURED", Outcome.APPLIED),
                org.assertj.core.groups.Tuple.tuple(4L, "REFUND", "CAPTURED", "REFUNDED", Outcome.APPLIED),
                org.assertj.core.groups.Tuple.tuple(4L, "REFUND", "REFUNDED", "REFUNDED", Outcome.REFUSED),
                org.assertj.core.groups.Tuple.tuple(4L, "REFUND", "REFUNDED", "REFUNDED", Outcome.DUPLICATE));
    }

    @Test
    void anEventIdReusedForADifferentEventIsRefused() {
        captured("P-4", 1_000_00);
        store.apply("P-4", "e-ref-1", new Refund(100_00), "merchant");
        assertThatThrownBy(() -> store.apply("P-4", "e-ref-1", new Refund(900_00), "merchant"))
                .hasMessage("event id e-ref-1 was already used for a different event");
        assertThat(store.state("P-4")).isEqualTo(new Captured(1_000_00, 100_00));
        assertThat(store.audit("P-4").getLast().outcome()).isEqualTo(Outcome.REFUSED);
    }

    @Test
    void unknownPaymentsAndDuplicateCreatesAreRefused() {
        store.create("P-3", 100);
        assertThatThrownBy(() -> store.create("P-3", 100)).hasMessageContaining("payment exists");
        assertThatThrownBy(() -> store.apply("P-404", "e", new Authorize("A"), "bank")).hasMessageContaining("no payment");
    }
}
