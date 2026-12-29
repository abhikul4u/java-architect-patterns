package io.github.abhikul4u.patterns.benchmarks.integrating;

import io.github.abhikul4u.patterns.integrating.tracking.ShipmentTracker;
import io.github.abhikul4u.patterns.integrating.translate.CourierATranslator;
import io.github.abhikul4u.patterns.integrating.translate.CourierBTranslator;
import io.github.abhikul4u.patterns.integrating.translate.CourierCTranslator;
import io.github.abhikul4u.patterns.integrating.translate.Normalizer;
import io.github.abhikul4u.patterns.integrating.validate.EventValidator;
import io.github.abhikul4u.patterns.integrating.webhook.InboxProcessor;
import io.github.abhikul4u.patterns.integrating.webhook.WebhookReceiver;
import io.github.abhikul4u.patterns.integrating.webhook.WebhookVerifier;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Claim in post 5: many messages into one canonical model. 10,000 courier updates across 2,000
 * shipments, each parsed, translated, corrected, validated and applied. Sequential, then on all
 * cores. Parallel is correct here only because the domain orders by event time and drops
 * duplicates, so arrival order doesn't matter (see ParallelProcessingTest).
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@Warmup(iterations = 3, time = 2)
@Measurement(iterations = 5, time = 2)
@Fork(2)
@State(Scope.Thread)
public class BatchThroughputBenchmark {

    private static final int MESSAGES = 10_000;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T12:00:00Z"), ZoneOffset.UTC);
    private static final String SECRET = "whsec_current";
    private static final String[] SCANS = {"PKD", "ITR", "HUB", "OFD", "DLVD"};

    private final Normalizer normalizer =
            new Normalizer(List.of(new CourierATranslator(), new CourierBTranslator(), new CourierCTranslator()));
    private final EventValidator validator = new EventValidator(CLOCK);
    private WebhookReceiver receiver;
    private InboxProcessor processor;

    /** Fills a fresh inbox before each call; this setup time is not measured. */
    @Setup(Level.Invocation)
    public void fillInbox() {
        WebhookVerifier verifier = new WebhookVerifier(List.of(SECRET), Duration.ofMinutes(5), CLOCK);
        receiver = new WebhookReceiver(Map.of("courier-b", verifier), 1e9, 1e9, CLOCK);
        processor = new InboxProcessor(normalizer, validator, new ShipmentTracker());
        long t = CLOCK.instant().getEpochSecond();
        for (int n = 0; n < MESSAGES; n++) {
            int shipment = n / SCANS.length;
            int step = n % SCANS.length;
            byte[] body = ("{\"scan_id\":\"B-" + n + "\",\"waybill\":\"WB" + (100_000 + shipment)
                    + "\",\"scan_type\":\"" + SCANS[step] + "\",\"scan_time\":\"29-12-2026 0" + (step + 1)
                    + ":00:00\",\"city\":\"Nagpur\"}").getBytes(StandardCharsets.UTF_8);
            receiver.receive("courier-b", "application/json", WebhookVerifier.sign(SECRET, t, body), body);
        }
    }

    @Benchmark
    public int sequential() {
        return processor.drain(receiver);
    }

    @Benchmark
    public int parallel() {
        return processor.drainParallel(receiver);
    }
}
