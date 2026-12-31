package io.github.abhikul4u.patterns.telling.checkout;

import io.github.abhikul4u.patterns.telling.events.PaymentEvent;
import io.github.abhikul4u.patterns.telling.pubsub.Topic;

import java.util.Objects;

/**
 * Moves events from the outbox to the topic, in order, and marks each one sent only after the
 * topic took it. If the relay stops between the two, the event is published again next time:
 * at least once, never zero times. Subscribers recognize the repeat by its event id.
 *
 * <p>Run one relay at a time (or lock rows with {@code FOR UPDATE SKIP LOCKED}), or two relays
 * publish the same rows and interleave a merchant's events. And read unsent rows, never "ids
 * above the last one sent": ids are assigned at insert, transactions commit in another order,
 * and a row that commits late would be skipped for good.
 */
public final class OutboxRelay {

    private final Outbox outbox;
    private final Topic<PaymentEvent> topic;

    public OutboxRelay(Outbox outbox, Topic<PaymentEvent> topic) {
        this.outbox = Objects.requireNonNull(outbox, "outbox");
        this.topic = Objects.requireNonNull(topic, "topic");
    }

    public int relayOnce() {
        int relayed = 0;
        for (Outbox.Entry entry : outbox.pending()) {
            topic.publish(entry.event());
            outbox.markSent(entry.sequence());
            relayed++;
        }
        return relayed;
    }
}
