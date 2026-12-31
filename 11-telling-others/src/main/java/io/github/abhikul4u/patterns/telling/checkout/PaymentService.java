package io.github.abhikul4u.patterns.telling.checkout;

import io.github.abhikul4u.patterns.telling.events.PaymentEvent;
import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Captured;
import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Method;
import io.github.abhikul4u.patterns.telling.observer.LocalEvents;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Captures a payment and decides who hears about it, and how.
 *
 * <ul>
 *   <li><b>Must happen with the payment:</b> the merchant's balance. That is a direct call in
 *       the same transaction, not an event: if it fails, the payment fails.</li>
 *   <li><b>Other services must hear, even after a crash:</b> the event goes to the outbox in the
 *       same transaction, and the relay publishes it to the topic for the merchant webhook, the
 *       receipt, loyalty points and analytics.</li>
 *   <li><b>This process wants to know:</b> cache eviction, metrics. Local listeners run after
 *       the transaction, and their failures are reported, never undo the payment.</li>
 * </ul>
 */
public final class PaymentService {

    /** The result of one capture. */
    public record Capture(Captured event, boolean duplicate, LocalEvents.Report local) {
    }

    private final Clock clock;
    private final Outbox outbox;
    private final LocalEvents<PaymentEvent> local;
    private final Map<String, Captured> captured = new HashMap<>();
    private final Map<String, Long> balances = new HashMap<>();

    public PaymentService(Clock clock, Outbox outbox, LocalEvents<PaymentEvent> local) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.outbox = Objects.requireNonNull(outbox, "outbox");
        this.local = Objects.requireNonNull(local, "local");
    }

    public Capture capture(String paymentId, String merchantId, long amountPaise, Method method) {
        Captured event;
        synchronized (this) { // stands for one database transaction
            Captured earlier = captured.get(paymentId);
            if (earlier != null) {
                if (earlier.merchantId().equals(merchantId) && earlier.amountPaise() == amountPaise
                        && earlier.method() == method) {
                    return new Capture(earlier, true, new LocalEvents.Report(0, List.of()));
                }
                throw new IllegalArgumentException("payment " + paymentId + " was already captured with different details");
            }
            event = new Captured("evt_cap_" + paymentId, paymentId, merchantId, amountPaise, method, clock.instant());
            long newBalance = Math.addExact(balances.getOrDefault(merchantId, 0L), amountPaise);
            captured.put(paymentId, event);
            balances.put(merchantId, newBalance);
            outbox.append(event);
        }
        // After the commit. A listener that throws is reported here; the payment stands.
        return new Capture(event, false, local.publish(event));
    }

    public synchronized long balance(String merchantId) {
        return balances.getOrDefault(merchantId, 0L);
    }

    public synchronized Optional<Captured> find(String paymentId) {
        return Optional.ofNullable(captured.get(paymentId));
    }
}
