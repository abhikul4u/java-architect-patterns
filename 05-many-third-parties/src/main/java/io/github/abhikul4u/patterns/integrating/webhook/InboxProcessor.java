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
                ShipmentEvent event = normalizer.normalize(item.partner(), flatten(JSON.readValue(item.rawBody(), MAP)));
                if (tracker.apply(event) == ShipmentTracker.Outcome.APPLIED) {
                    applied++;
                }
            } catch (TranslationException | JacksonException e) {
                parkingLot.add(new Parked(item, e.getMessage()));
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
