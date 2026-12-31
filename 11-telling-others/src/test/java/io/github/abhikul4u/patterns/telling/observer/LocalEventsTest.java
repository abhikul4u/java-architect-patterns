package io.github.abhikul4u.patterns.telling.observer;

import io.github.abhikul4u.patterns.telling.events.PaymentEvent;
import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Captured;
import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Failed;
import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Method;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class LocalEventsTest {

    private static final Instant AT = Instant.parse("2026-12-31T06:00:00Z");

    private static Captured captured(String id) {
        return new Captured("evt_" + id, id, "M100001", 1_180_00, Method.UPI, AT);
    }

    @Test
    void listenersHearOnlyTheTypesTheyAskedFor() {
        LocalEvents<PaymentEvent> events = new LocalEvents<>();
        List<String> heard = new ArrayList<>();
        events.subscribe("all", PaymentEvent.class, e -> heard.add("all:" + e.paymentId()));
        events.subscribe("captures", Captured.class, e -> heard.add("captured:" + e.amountPaise()));

        events.publish(captured("p1"));
        events.publish(new Failed("evt_f2", "p2", "M100001", "BANK_DECLINED", AT));

        assertThat(heard).containsExactly("all:p1", "captured:118000", "all:p2");
    }

    @Test
    void oneFailingListenerDoesNotStopTheOthersAndIsReported() {
        LocalEvents<PaymentEvent> events = new LocalEvents<>();
        List<String> heard = new ArrayList<>();
        events.subscribe("cache", Captured.class, e -> heard.add("cache"));
        events.subscribe("metrics", Captured.class, e -> {
            throw new IllegalStateException("payer 98xxxxxx10 not found"); // the message is not kept
        });
        events.subscribe("audit", Captured.class, e -> heard.add("audit"));

        LocalEvents.Report report = events.publish(captured("p1"));

        assertThat(heard).containsExactly("cache", "audit");
        assertThat(report.delivered()).isEqualTo(2);
        assertThat(report.failures()).containsExactly(
                new LocalEvents.Failure("metrics", "Captured", "IllegalStateException"));
    }

    @Test
    void aClosedSubscriptionHearsNothingAndIsForgotten() {
        LocalEvents<PaymentEvent> events = new LocalEvents<>();
        List<String> heard = new ArrayList<>();
        LocalEvents.Subscription sub = events.subscribe("widget", Captured.class, e -> heard.add(e.paymentId()));
        events.publish(captured("p1"));

        sub.close();
        sub.close(); // closing twice is harmless
        events.publish(captured("p2"));

        assertThat(heard).containsExactly("p1");
        assertThat(sub.active()).isFalse();
        assertThat(events.listenerCount()).isZero();
    }

    @Test
    void changesDuringAPublishAreSafe() {
        LocalEvents<PaymentEvent> events = new LocalEvents<>();
        List<String> heard = new ArrayList<>();
        AtomicReference<LocalEvents.Subscription> second = new AtomicReference<>();
        events.subscribe("first", Captured.class, e -> {
            heard.add("first");
            second.get().close(); // removes a listener that has not run yet
            events.subscribe("late", Captured.class, x -> heard.add("late")); // joins from the next event
        });
        second.set(events.subscribe("second", Captured.class, e -> heard.add("second")));

        LocalEvents.Report report = events.publish(captured("p1"));

        assertThat(heard).containsExactly("first");
        assertThat(report.delivered()).isEqualTo(1);
        heard.clear();
        events.publish(captured("p2"));
        assertThat(heard).containsExactly("first", "late");
    }

    @Test
    void aFullExecutorIsReportedAndTheOtherListenersAreStillScheduled() throws Exception {
        LocalEvents<PaymentEvent> events = new LocalEvents<>();
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch ran = new CountDownLatch(2);
        List<LocalEvents.Failure> failures = new CopyOnWriteArrayList<>();
        for (String name : List.of("analytics", "loyalty", "fraud-features")) {
            events.subscribe(name, Captured.class, e -> {
                try {
                    release.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
                ran.countDown();
            });
        }
        // One worker and room for one waiting task: the third listener can't be taken.
        ThreadPoolExecutor bounded = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1));
        try {
            int scheduled = events.publishAsync(captured("p1"), bounded, failures::add);

            assertThat(scheduled).isEqualTo(2);
            assertThat(failures).containsExactly(
                    new LocalEvents.Failure("fraud-features", "Captured", "RejectedExecutionException"));
            release.countDown();
            assertThat(ran.await(5, TimeUnit.SECONDS)).isTrue();
        } finally {
            bounded.shutdownNow();
        }
    }

    @Test
    void asyncPublishDoesNotWaitForASlowListenerAndSendsFailuresToTheSink() throws Exception {
        LocalEvents<PaymentEvent> events = new LocalEvents<>();
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch slowDone = new CountDownLatch(1);
        AtomicReference<String> slowThread = new AtomicReference<>();
        List<LocalEvents.Failure> failures = new CopyOnWriteArrayList<>();
        events.subscribe("analytics", Captured.class, e -> {
            slowThread.set(Thread.currentThread().getName());
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            slowDone.countDown();
        });
        events.subscribe("loyalty", Captured.class, e -> {
            throw new UnsupportedOperationException();
        });

        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            long start = System.nanoTime();
            int scheduled = events.publishAsync(captured("p1"), pool, failures::add);
            long tookMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

            assertThat(scheduled).isEqualTo(2);
            assertThat(tookMillis).isLessThan(1_000); // the publisher did not wait for the slow listener
            assertThat(slowDone.getCount()).isEqualTo(1);
            release.countDown();
            assertThat(slowDone.await(5, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(slowThread.get()).isNotEqualTo(Thread.currentThread().getName());
        assertThat(failures).containsExactly(
                new LocalEvents.Failure("loyalty", "Captured", "UnsupportedOperationException"));
    }
}
