package io.github.abhikul4u.patterns.benchmarks.telling;

import io.github.abhikul4u.patterns.telling.classic.LiveTotals;
import io.github.abhikul4u.patterns.telling.classic.TotalsWidget;
import io.github.abhikul4u.patterns.telling.events.PaymentEvent;
import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Captured;
import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Method;
import io.github.abhikul4u.patterns.telling.observer.LocalEvents;
import io.github.abhikul4u.patterns.telling.pubsub.Topic;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Claims in post 11. (1) What Observer adds over calling five methods directly, synchronously
 * and when each listener is handed to an executor. (2) What leaked listeners cost on every update,
 * besides memory. (3) The round trip of one message through an in-memory topic to a subscriber's
 * thread, the floor under any broker.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class TellingBenchmark {

    private static final Captured EVENT = new Captured("evt_cap_pay_1", "pay_1", "M100001", 1_180_00, Method.UPI,
            Instant.parse("2026-12-31T06:00:00Z"));

    private long sink;
    private List<Consumer<Captured>> direct;
    private LocalEvents<PaymentEvent> events;
    private ExecutorService pool;

    private Topic<PaymentEvent> topic;
    private final AtomicLong delivered = new AtomicLong();

    @Setup
    public void setUp() {
        direct = new ArrayList<>();
        events = new LocalEvents<>();
        for (int i = 0; i < 5; i++) {
            Consumer<Captured> listener = e -> sink += e.amountPaise();
            direct.add(listener);
            events.subscribe("listener-" + i, Captured.class, listener);
        }
        pool = Executors.newVirtualThreadPerTaskExecutor();
        topic = new Topic<>("payments", PaymentEvent::merchantId, new Topic.Options(1, 1_024, 1, Duration.ZERO));
        topic.subscribe("webhook", e -> delivered.incrementAndGet());
    }

    @TearDown
    public void tearDown() {
        pool.close();
        topic.close();
    }

    @Benchmark
    public long fiveDirectCalls() {
        for (Consumer<Captured> listener : direct) {
            listener.accept(EVENT);
        }
        return sink;
    }

    @Benchmark
    public LocalEvents.Report observerPublishFive() {
        return events.publish(EVENT);
    }

    @Benchmark
    public int observerPublishFiveAsync() {
        return events.publishAsync(EVENT, pool, f -> { });
    }

    @Benchmark
    public long topicRoundTrip() {
        long before = delivered.get();
        topic.publish(EVENT);
        while (delivered.get() == before) {
            Thread.onSpinWait();
        }
        return delivered.get();
    }

    /** One update to the live totals, with a number of widgets that were never closed. */
    @State(Scope.Benchmark)
    public static class Leak {
        @Param({"10", "10000"})
        public int leakedWidgets;
        LiveTotals totals;

        @Setup(Level.Trial)
        public void setUp() {
            totals = new LiveTotals();
            for (int i = 0; i < leakedWidgets; i++) {
                new TotalsWidget(totals, "M" + (100_000 + i % 50));
            }
        }
    }

    @Benchmark
    public int updateWithLeakedWidgets(Leak leak) {
        leak.totals.update("M100001", 52_000_00);
        return leak.totals.listenerCount();
    }
}
