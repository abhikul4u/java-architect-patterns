package io.github.abhikul4u.patterns.integrating.webhook;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;
import io.github.abhikul4u.patterns.integrating.tracking.ShipmentTracker;
import io.github.abhikul4u.patterns.integrating.translate.Normalizer;
import io.github.abhikul4u.patterns.integrating.translate.TranslationException;
import io.github.abhikul4u.patterns.integrating.validate.EventValidator;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Works through the inbox: parse, normalize (translate and correct), validate, apply to the domain.
 *
 * <p>A message we can't understand, or that fails validation, goes to a parking lot with the reason,
 * for a person to look at. It is never dropped and never retried forever.
 *
 * <p>Every step is thread-safe and the domain doesn't care about arrival order (it orders by event
 * time and drops duplicates), so {@link #drainParallel} can process many messages at once. In
 * production that is several consumers on a queue partitioned by shipment.
 */
public final class InboxProcessor {

    public record Parked(WebhookReceiver.InboxItem item, String reason) {
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();   // thread-safe, build once
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() { };

    private final Normalizer normalizer;
    private final EventValidator validator;
    private final ShipmentTracker tracker;
    private final Queue<Parked> parkingLot = new ConcurrentLinkedQueue<>();

    public InboxProcessor(Normalizer normalizer, EventValidator validator, ShipmentTracker tracker) {
        this.normalizer = normalizer;
        this.validator = validator;
        this.tracker = tracker;
    }

    /** Processes everything waiting, one at a time; returns how many updates changed a shipment. */
    public int drain(WebhookReceiver receiver) {
        int applied = 0;
        WebhookReceiver.InboxItem item;
        while ((item = receiver.inbox().poll()) != null) {
            if (process(item)) {
                applied++;
            }
        }
        return applied;
    }

    /** Processes everything waiting on all cores. Same results as {@link #drain}, in less time. */
    public int drainParallel(WebhookReceiver receiver) {
        List<WebhookReceiver.InboxItem> batch = new ArrayList<>();
        receiver.inbox().drainTo(batch);
        return (int) batch.parallelStream().filter(this::process).count();
    }

    /** Returns true if the event changed a shipment's status. */
    private boolean process(WebhookReceiver.InboxItem item) {
        try {
            Map<String, Object> json = JSON.readValue(item.rawBody(), MAP);
            if (json == null) {                           // the body was the JSON literal null
                throw new TranslationException("body is not a JSON object");
            }
            ShipmentEvent event = normalizer.normalize(item.partner(), flatten(json));
            List<String> problems = validator.problems(event);
            if (!problems.isEmpty()) {
                parkingLot.add(new Parked(item, "invalid: " + String.join("; ", problems)));
                return false;
            }
            return tracker.apply(event) == ShipmentTracker.Outcome.APPLIED;
        } catch (TranslationException | JacksonException e) {
            parkingLot.add(new Parked(item, e.getMessage()));
        } catch (RuntimeException e) {
            // A bug of ours, not a bad message. The item is already off the queue, so park it
            // rather than lose it; replay it once the bug is fixed. (With an inbox table, the
            // row is marked done only after success, so a crash can't lose it at all.)
            parkingLot.add(new Parked(item, "unexpected: " + e));
        }
        return false;
    }

    public List<Parked> parkingLot() {
        return List.copyOf(parkingLot);
    }

    /** Partners send numbers as numbers and text as text; translators read text. */
    private static Map<String, String> flatten(Map<String, Object> json) {
        Map<String, String> out = new HashMap<>();
        json.forEach((k, v) -> {
            if (v != null) {
                out.put(k, v.toString());
            }
        });
        return out;
    }
}
