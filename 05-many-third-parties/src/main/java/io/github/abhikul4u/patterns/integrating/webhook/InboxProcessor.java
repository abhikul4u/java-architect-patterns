package io.github.abhikul4u.patterns.integrating.webhook;

import io.github.abhikul4u.patterns.integrating.audit.AuditEntry;
import io.github.abhikul4u.patterns.integrating.audit.AuditTrail;
import io.github.abhikul4u.patterns.integrating.audit.InMemoryAuditTrail;
import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;
import io.github.abhikul4u.patterns.integrating.tracking.ShipmentTracker;
import io.github.abhikul4u.patterns.integrating.translate.CorrectionLog;
import io.github.abhikul4u.patterns.integrating.translate.Normalizer;
import io.github.abhikul4u.patterns.integrating.translate.TranslationException;
import io.github.abhikul4u.patterns.integrating.validate.EventValidator;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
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
 *
 * <p>Every message ends with exactly one audit entry: PARKED with the reason, or the tracker's
 * outcome (APPLIED, DUPLICATE, OLDER_THAN_CURRENT, AFTER_FINAL_STATE, NEEDS_REVIEW), with the
 * event id, the mapping version and the corrections applied. Together with the receiver's
 * RECEIVED entry, any shipment status can be traced back to the exact partner bytes behind it.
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
    private final AuditTrail audit;
    private final Clock clock;

    public InboxProcessor(Normalizer normalizer, EventValidator validator, ShipmentTracker tracker) {
        this(normalizer, validator, tracker, new InMemoryAuditTrail(), Clock.systemUTC());
    }

    public InboxProcessor(Normalizer normalizer, EventValidator validator, ShipmentTracker tracker,
                          AuditTrail audit, Clock clock) {
        this.normalizer = normalizer;
        this.validator = validator;
        this.tracker = tracker;
        this.audit = audit;
        this.clock = clock;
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
            CorrectionLog fixes = new CorrectionLog();
            ShipmentEvent event = normalizer.normalize(item.partner(), flatten(json), fixes);
            String version = normalizer.mappingVersion(item.partner());
            List<String> problems = validator.problems(event);
            if (!problems.isEmpty()) {
                park(item, event.eventId(), "invalid: " + String.join("; ", problems), version, fixes.applied());
                return false;
            }
            ShipmentTracker.Outcome outcome = tracker.apply(event);
            audit.record(new AuditEntry(clock.instant(), item.id(), item.partner(), AuditEntry.Stage.valueOf(outcome.name()),
                    event.eventId(), event.trackingId() + " " + event.status(), version, fixes.applied()));
            return outcome == ShipmentTracker.Outcome.APPLIED;
        } catch (TranslationException e) {
            park(item, "", e.getMessage(), "", List.of());     // our own messages: field names, never values
        } catch (JacksonException e) {
            // Parser messages can quote parts of the body; the trail records only the kind of failure.
            park(item, "", "not valid JSON (" + e.getClass().getSimpleName() + ")", "", List.of());
        } catch (RuntimeException e) {
            // A bug of ours, not a bad message. The item is already off the queue, so park it
            // rather than lose it; replay it once the bug is fixed. (With an inbox table, the
            // row is marked done only after success, so a crash can't lose it at all.)
            park(item, "", "unexpected: " + e, "", List.of());
        }
        return false;
    }

    private void park(WebhookReceiver.InboxItem item, String eventId, String reason, String version, List<String> fixes) {
        parkingLot.add(new Parked(item, reason));
        audit.record(new AuditEntry(clock.instant(), item.id(), item.partner(), AuditEntry.Stage.PARKED,
                eventId, reason, version, fixes));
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
