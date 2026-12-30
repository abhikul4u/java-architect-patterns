package io.github.abhikul4u.patterns.lookalikes.state;

import io.github.abhikul4u.patterns.lookalikes.state.TransitionRecord.Outcome;

import java.time.Clock;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Holds each payment's current state and applies events to it safely.
 *
 * <ul>
 *   <li><b>One winner:</b> each change is a compare and set on the payment's current version, so two
 *       refunds racing for the same money can't both succeed.</li>
 *   <li><b>Idempotent:</b> an event id seen before is not applied again. Banks and webhooks deliver
 *       the same event more than once (post 5). The same id with different content is refused.</li>
 *   <li><b>Audited:</b> creation and every attempt, applied, duplicate or refused, is recorded.</li>
 * </ul>
 * In a database, the same thing is a conditional update on a version column, plus a unique key on
 * (payment id, event id), in one transaction with the audit row.
 */
public final class PaymentStore {

    private record Current(PaymentState state, long version, Map<String, PaymentEvent> seenEvents) {
    }

    /** What happened to one event. */
    public record Result(PaymentState state, long version, Outcome outcome) {
    }

    private final Map<String, AtomicReference<Current>> payments = new ConcurrentHashMap<>();
    private final List<TransitionRecord> audit = new CopyOnWriteArrayList<>();
    private final Clock clock;

    public PaymentStore(Clock clock) {
        this.clock = clock;
    }

    public void create(String paymentId, long amountPaise) {
        Current first = new Current(new PaymentState.Created(amountPaise), 1, Map.of());
        if (payments.putIfAbsent(paymentId, new AtomicReference<>(first)) != null) {
            throw new IllegalArgumentException("payment exists: " + paymentId);
        }
        audit.add(new TransitionRecord(paymentId, 1, clock.instant(), "system", "create", "CREATE",
                "NONE", first.state().name(), Outcome.APPLIED));
    }

    public Result apply(String paymentId, String eventId, PaymentEvent event, String actor) {
        Objects.requireNonNull(eventId, "eventId");
        AtomicReference<Current> ref = payments.get(paymentId);
        if (ref == null) {
            throw new IllegalArgumentException("no payment " + paymentId);
        }
        while (true) {
            Current before = ref.get();
            PaymentEvent earlier = before.seenEvents().get(eventId);
            if (earlier != null) {
                if (!earlier.equals(event)) {   // same id, different content: a client bug or tampering, never a retry
                    record(paymentId, before.version(), actor, eventId, event, before.state(), before.state(), Outcome.REFUSED);
                    throw new IllegalArgumentException("event id " + eventId + " was already used for a different event");
                }
                record(paymentId, before.version(), actor, eventId, event, before.state(), before.state(), Outcome.DUPLICATE);
                return new Result(before.state(), before.version(), Outcome.DUPLICATE);
            }
            PaymentState next;
            try {
                next = Transitions.apply(before.state(), event);
            } catch (IllegalTransitionException refused) {
                record(paymentId, before.version(), actor, eventId, event, before.state(), before.state(), Outcome.REFUSED);
                throw refused;
            }
            Map<String, PaymentEvent> seen = new HashMap<>(before.seenEvents());
            seen.put(eventId, event);
            Current after = new Current(next, before.version() + 1, Map.copyOf(seen));
            if (ref.compareAndSet(before, after)) {
                record(paymentId, after.version(), actor, eventId, event, before.state(), next, Outcome.APPLIED);
                return new Result(next, after.version(), Outcome.APPLIED);
            }
            // Someone else changed the payment first: re-read and decide again on the new state.
        }
    }

    public PaymentState state(String paymentId) {
        return payments.get(paymentId).get().state();
    }

    /**
     * Attempts for one payment, in version order. An applied change carries the version it produced;
     * a refused or duplicate attempt carries the version it saw, so it sorts after the change that made it.
     */
    public List<TransitionRecord> audit(String paymentId) {
        return audit.stream().filter(r -> r.paymentId().equals(paymentId))
                .sorted(Comparator.comparingLong(TransitionRecord::version)
                        .thenComparing(r -> r.outcome() == Outcome.APPLIED ? 0 : 1))
                .toList();
    }

    private void record(String paymentId, long version, String actor, String eventId, PaymentEvent event,
                        PaymentState from, PaymentState to, Outcome outcome) {
        audit.add(new TransitionRecord(paymentId, version, clock.instant(), actor, eventId,
                event.name(), from.name(), to.name(), outcome));
    }
}
