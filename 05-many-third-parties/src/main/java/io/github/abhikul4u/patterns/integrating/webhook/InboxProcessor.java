package io.github.abhikul4u.patterns.integrating.webhook;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;
import io.github.abhikul4u.patterns.integrating.tracking.ShipmentTracker;
import io.github.abhikul4u.patterns.integrating.translate.Normalizer;
import io.github.abhikul4u.patterns.integrating.translate.TranslationException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Works through the inbox: parse, normalize, apply to the domain.
 *
 * <p>A message we can't understand goes to a parking lot with the reason, for a person to look
 * at. It is never dropped and never retried forever: a malformed message stays malformed.
 */
public final class InboxProcessor {

    public record Parked(WebhookReceiver.InboxItem item, String reason) {
    }

    private static final JsonMapper JSON = JsonMapper.builder().build();   // thread-safe, build once
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() { };

    private final Normalizer normalizer;
    private final ShipmentTracker tracker;
    private final List<Parked> parkingLot = new ArrayList<>();

    public InboxProcessor(Normalizer normalizer, ShipmentTracker tracker) {
        this.normalizer = normalizer;
        this.tracker = tracker;
    }

    /** Processes everything waiting; returns how many updates reached the domain. */
    public int drain(WebhookReceiver receiver) {
        int applied = 0;
        WebhookReceiver.InboxItem item;
        while ((item = receiver.inbox().poll()) != null) {
            try {
                Map<String, Object> json = JSON.readValue(item.rawBody(), MAP);
                if (json == null) {                           // the body was the JSON literal null
                    throw new TranslationException("body is not a JSON object");
                }
                ShipmentEvent event = normalizer.normalize(item.partner(), flatten(json));
                if (tracker.apply(event) == ShipmentTracker.Outcome.APPLIED) {
                    applied++;
                }
            } catch (TranslationException | JacksonException e) {
                parkingLot.add(new Parked(item, e.getMessage()));
            } catch (RuntimeException e) {
                // A bug of ours, not a bad message. The item is already off the queue, so park it
                // rather than lose it; replay it once the bug is fixed. (With an inbox table, the
                // row is marked done only after success, so a crash can't lose it at all.)
                parkingLot.add(new Parked(item, "unexpected: " + e));
            }
        }
        return applied;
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
