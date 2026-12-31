package io.github.abhikul4u.patterns.telling.pubsub;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * Makes a subscriber safe to deliver to twice. It remembers the ids it has finished and skips a
 * message it has seen. An id is remembered only after the handler returns, so a message whose
 * handling failed is handled again when it comes back.
 *
 * <p>This keeps the most recent {@code window} ids in memory, which is enough for a broker's
 * redelivery within minutes, and is lost on restart. In production the ids go in a table with a
 * unique key, written in the same transaction as the handler's own change.
 *
 * <p>It assumes messages with the same id arrive on the same partition, one at a time, which is
 * true when the id's message always has the same key.
 */
public final class IdempotentHandler<E> implements Topic.Handler<E> {

    private final Topic.Handler<E> delegate;
    private final Function<E, String> idOf;
    private final Map<String, Boolean> seen;
    private final AtomicLong skipped = new AtomicLong();

    public IdempotentHandler(Topic.Handler<E> delegate, Function<E, String> idOf, int window) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.idOf = Objects.requireNonNull(idOf, "idOf");
        if (window < 1) {
            throw new IllegalArgumentException("window must be at least 1");
        }
        this.seen = new LinkedHashMap<>() {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
                return size() > window;
            }
        };
    }

    @Override
    public void handle(E message) throws Exception {
        String id = idOf.apply(message);
        synchronized (seen) {
            if (seen.containsKey(id)) {
                skipped.incrementAndGet();
                return;
            }
        }
        delegate.handle(message);
        synchronized (seen) {
            seen.put(id, Boolean.TRUE);
        }
    }

    public long skipped() {
        return skipped.get();
    }
}
