package io.github.abhikul4u.patterns.integrating.webhook;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentStatus;
import io.github.abhikul4u.patterns.integrating.tracking.ShipmentTracker;
import io.github.abhikul4u.patterns.integrating.translate.CourierBTranslator;
import io.github.abhikul4u.patterns.integrating.translate.Normalizer;
import io.github.abhikul4u.patterns.integrating.validate.EventValidator;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Many messages, shuffled, with duplicates, processed in parallel, must end exactly where the
 * sequential run ends. That works because the domain orders by event time and drops duplicates.
 */
class ParallelProcessingTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-29T12:00:00Z"), ZoneOffset.UTC);
    private static final String[] SCANS = {"PKD", "ITR", "HUB", "OFD", "DLVD"};

    private static List<String> messages() {
        List<String> out = new ArrayList<>();
        for (int s = 0; s < 500; s++) {
            for (int i = 0; i < SCANS.length; i++) {
                String body = "{\"scan_id\":\"B-" + s + "-" + i + "\",\"waybill\":\"WB" + (100_000 + s)
                        + "\",\"scan_type\":\"" + SCANS[i] + "\",\"scan_time\":\"29-12-2026 0" + (i + 1) + ":00:00\"}";
                out.add(body);
                if (i % 2 == 0) {
                    out.add(body);                          // partners resend
                }
            }
        }
        Collections.shuffle(out, new Random(42));           // and deliver out of order
        return out;
    }

    private static ShipmentTracker run(boolean parallel) {
        String secret = "whsec_current";
        WebhookVerifier verifier = new WebhookVerifier(List.of(secret), Duration.ofMinutes(5), CLOCK);
        WebhookReceiver receiver = new WebhookReceiver(Map.of("courier-b", verifier), 1e9, 1e9, CLOCK);
        ShipmentTracker tracker = new ShipmentTracker();
        InboxProcessor processor = new InboxProcessor(new Normalizer(List.of(new CourierBTranslator())),
                new EventValidator(CLOCK), tracker);
        for (String body : messages()) {
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            receiver.receive("courier-b", "application/json",
                    WebhookVerifier.sign(secret, CLOCK.instant().getEpochSecond(), b), b);
        }
        if (parallel) {
            processor.drainParallel(receiver);
        } else {
            processor.drain(receiver);
        }
        assertThat(processor.parkingLot()).isEmpty();
        return tracker;
    }

    @Test
    void parallelProcessingEndsExactlyWhereSequentialDoes() {
        ShipmentTracker sequential = run(false);
        ShipmentTracker parallel = run(true);
        for (int s = 0; s < 500; s++) {
            String id = "WB" + (100_000 + s);
            assertThat(parallel.find("courier-b", id).orElseThrow().status())
                    .isEqualTo(sequential.find("courier-b", id).orElseThrow().status())
                    .isEqualTo(ShipmentStatus.DELIVERED);
        }
    }
}
