package io.github.abhikul4u.patterns.telling.checkout;

import io.github.abhikul4u.patterns.telling.events.PaymentEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Events waiting to be published. In production this is a table written in the same database
 * transaction as the payment, so the payment and the news of it are saved together or not at all.
 */
public final class Outbox {

    /** One event to publish, with its place in line. */
    public record Entry(long sequence, PaymentEvent event, boolean sent) {
    }

    private final List<Entry> entries = new ArrayList<>();

    synchronized void append(PaymentEvent event) {
        entries.add(new Entry(entries.size() + 1L, event, false));
    }

    public synchronized List<Entry> pending() {
        return entries.stream().filter(e -> !e.sent()).toList();
    }

    public synchronized void markSent(long sequence) {
        int index = Math.toIntExact(sequence - 1);
        Entry entry = entries.get(index);
        entries.set(index, new Entry(entry.sequence(), entry.event(), true));
    }
}
