package io.github.abhikul4u.patterns.telling.observer;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

/**
 * Observer inside one process. The subject keeps a list of listeners and tells each one about
 * an event; it knows nothing else about them.
 *
 * <p>Four production rules the textbook version leaves out:
 * <ul>
 *   <li>Subscribing returns a {@link Subscription}. Closing it removes the listener, so an
 *       object that subscribed can't be kept alive, and called, after its owner is gone
 *       (the lapsed-listener leak).</li>
 *   <li>One failing listener does not stop the others, and the failure is reported, never
 *       swallowed. Only the exception's type is kept: messages can carry personal data.</li>
 *   <li>Publishing works on a snapshot of the list, so listeners can subscribe and unsubscribe
 *       safely while an event is being delivered. A listener closed during a delivery is not
 *       called after it was closed.</li>
 *   <li>{@link #publish} runs every listener on the caller's thread, so the caller waits for all
 *       of them. {@link #publishAsync} hands each listener to an executor and returns at once;
 *       the caller no longer waits, and no longer hears about failures, so they go to a sink.</li>
 * </ul>
 */
public final class LocalEvents<E> {

    /** A handle to one listener. Close it when the listener's owner goes away. */
    public interface Subscription extends AutoCloseable {
        @Override
        void close();

        boolean active();
    }

    /** One listener that threw, by name and exception type. */
    public record Failure(String listener, String eventType, String error) {
    }

    /** What a synchronous publish did. */
    public record Report(int delivered, List<Failure> failures) {
        public Report {
            failures = List.copyOf(failures);
        }
    }

    private final CopyOnWriteArrayList<Entry<?>> entries = new CopyOnWriteArrayList<>();

    /** Listens for events of {@code type} and its subtypes. */
    public <T extends E> Subscription subscribe(String name, Class<T> type, Consumer<? super T> listener) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(listener, "listener");
        Entry<T> entry = new Entry<>(name, type, listener);
        entries.add(entry);
        return entry;
    }

    /** Tells every matching listener, one after another, on this thread. */
    public Report publish(E event) {
        Objects.requireNonNull(event, "event");
        int delivered = 0;
        List<Failure> failures = new ArrayList<>();
        for (Entry<?> entry : entries) { // iterates a snapshot
            if (!entry.matches(event)) {
                continue;
            }
            try {
                if (entry.deliver(event)) {
                    delivered++;
                }
            } catch (RuntimeException e) {
                failures.add(entry.failure(event, e));
            }
        }
        return new Report(delivered, failures);
    }

    /**
     * Hands each matching listener to {@code executor} and returns how many were scheduled.
     * The event lives only in memory until each listener has run: if the process stops first,
     * it is lost. Anything that must not be lost goes through an outbox and a broker instead.
     * Give it a bounded executor: an unbounded one turns a slow listener into a growing pile of
     * waiting tasks. When the executor refuses a task, that listener's failure is reported and
     * the other listeners are still scheduled.
     */
    public int publishAsync(E event, Executor executor, Consumer<Failure> onFailure) {
        Objects.requireNonNull(event, "event");
        Objects.requireNonNull(executor, "executor");
        Objects.requireNonNull(onFailure, "onFailure");
        int scheduled = 0;
        for (Entry<?> entry : entries) {
            if (!entry.matches(event)) {
                continue;
            }
            try {
                executor.execute(() -> {
                    try {
                        entry.deliver(event);
                    } catch (RuntimeException e) {
                        onFailure.accept(entry.failure(event, e));
                    }
                });
                scheduled++;
            } catch (RejectedExecutionException e) { // a bounded executor is full: report it, tell the rest
                onFailure.accept(entry.failure(event, e));
            }
        }
        return scheduled;
    }

    public int listenerCount() {
        return entries.size();
    }

    private final class Entry<T> implements Subscription {
        private final String name;
        private final Class<T> type;
        private final Consumer<? super T> listener;
        private volatile boolean active = true;

        private Entry(String name, Class<T> type, Consumer<? super T> listener) {
            this.name = name;
            this.type = type;
            this.listener = listener;
        }

        boolean matches(Object event) {
            return type.isInstance(event);
        }

        boolean deliver(Object event) {
            if (!active) {
                return false;
            }
            listener.accept(type.cast(event));
            return true;
        }

        Failure failure(Object event, RuntimeException e) {
            return new Failure(name, event.getClass().getSimpleName(), e.getClass().getSimpleName());
        }

        @Override
        public void close() {
            active = false;
            entries.remove(this);
        }

        @Override
        public boolean active() {
            return active;
        }
    }
}
