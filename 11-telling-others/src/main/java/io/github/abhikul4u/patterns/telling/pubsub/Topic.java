package io.github.abhikul4u.patterns.telling.pubsub;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * Publish-Subscribe in memory, with the behavior a real broker gives you and your code must
 * expect. Publishers know the topic, never the subscribers.
 *
 * <ul>
 *   <li><b>Fan-out:</b> every subscription gets its own copy of every message, in its own
 *       queues, worked by its own threads. A slow subscriber never slows the publisher or the
 *       other subscribers.</li>
 *   <li><b>Order per key, not overall:</b> each subscription has a fixed number of partitions,
 *       and a message goes to the partition its key hashes to. One thread works each partition,
 *       so messages with the same key (a merchant, say) arrive in the order they were published.</li>
 *   <li><b>At least once:</b> a handler that throws gets the message again, up to
 *       {@code maxAttempts} times, in place, so order is kept. After that the message goes to the
 *       dead letters with the error's type, and the partition moves on. So handlers must be
 *       idempotent, and someone must watch the dead letters. Retrying in place holds up the
 *       messages behind it on the same partition, so keep the attempts few and short; a receiver
 *       that can be down for hours needs a retry queue with growing delays instead.</li>
 *   <li><b>Bounded:</b> each partition queue has a capacity. A message that doesn't fit is not
 *       dropped silently: it becomes a dead letter for that subscription. A durable broker keeps
 *       far more, on disk, but it too has a limit, and you decide what happens there.</li>
 * </ul>
 */
public final class Topic<E> implements AutoCloseable {

    /** How a subscription is worked. */
    public record Options(int partitions, int capacity, int maxAttempts, Duration retryDelay) {
        public Options {
            if (partitions < 1 || capacity < 1 || maxAttempts < 1) {
                throw new IllegalArgumentException("partitions, capacity and maxAttempts must be at least 1");
            }
            Objects.requireNonNull(retryDelay, "retryDelay");
        }
    }

    /** Receives one message. Returning normally acknowledges it; throwing asks for it again. */
    @FunctionalInterface
    public interface Handler<E> {
        void handle(E message) throws Exception;
    }

    /** A message a subscription could not take. */
    public record DeadLetter<E>(String subscription, E message, int attempts, String reason) {
    }

    /** A handle to one subscription. Closing it stops delivery to it. */
    public interface Subscription extends AutoCloseable {
        String name();

        @Override
        void close();
    }

    private final String name;
    private final Function<E, String> keyOf;
    private final Options options;
    private final CopyOnWriteArrayList<Sub> subscriptions = new CopyOnWriteArrayList<>();
    private final ConcurrentLinkedQueue<DeadLetter<E>> deadLetters = new ConcurrentLinkedQueue<>();
    private final AtomicLong published = new AtomicLong();
    private volatile boolean open = true;

    public Topic(String name, Function<E, String> keyOf, Options options) {
        this.name = Objects.requireNonNull(name, "name");
        this.keyOf = Objects.requireNonNull(keyOf, "keyOf");
        this.options = Objects.requireNonNull(options, "options");
    }

    public synchronized Subscription subscribe(String subscriptionName, Handler<E> handler) {
        Objects.requireNonNull(subscriptionName, "subscriptionName");
        Objects.requireNonNull(handler, "handler");
        if (!open) {
            throw new IllegalStateException("topic " + name + " is closed");
        }
        if (subscriptions.stream().anyMatch(s -> s.name.equals(subscriptionName))) {
            throw new IllegalArgumentException("subscription " + subscriptionName + " already exists");
        }
        Sub sub = new Sub(subscriptionName, handler);
        subscriptions.add(sub);
        sub.start();
        return sub;
    }

    /** Puts the message in every subscription's queue for its key, and returns. */
    public void publish(E message) {
        Objects.requireNonNull(message, "message");
        if (!open) {
            throw new IllegalStateException("topic " + name + " is closed");
        }
        String key = Objects.requireNonNull(keyOf.apply(message), "key");
        int partition = Math.floorMod(key.hashCode(), options.partitions());
        for (Sub sub : subscriptions) {
            sub.offer(partition, message);
        }
        published.incrementAndGet();
    }

    public List<DeadLetter<E>> deadLetters() {
        return List.copyOf(deadLetters);
    }

    public long published() {
        return published.get();
    }

    /** Waits until every subscription has finished every message it was given. For tests and shutdown. */
    public boolean awaitIdle(Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (subscriptions.stream().allMatch(s -> s.pending.get() == 0)) {
                return true;
            }
            Thread.sleep(1);
        }
        return false;
    }

    @Override
    public synchronized void close() {
        open = false;
        for (Sub sub : subscriptions) {
            sub.close();
        }
    }

    private final class Sub implements Subscription {
        private final String name;
        private final Handler<E> handler;
        private final List<LinkedBlockingQueue<E>> queues = new ArrayList<>();
        private final List<Thread> workers = new ArrayList<>();
        private final AtomicInteger pending = new AtomicInteger();
        private volatile boolean running = true;

        private Sub(String name, Handler<E> handler) {
            this.name = name;
            this.handler = handler;
            for (int i = 0; i < options.partitions(); i++) {
                queues.add(new LinkedBlockingQueue<>(options.capacity()));
            }
        }

        void start() {
            for (int i = 0; i < queues.size(); i++) {
                LinkedBlockingQueue<E> queue = queues.get(i);
                workers.add(Thread.ofVirtual().name(Topic.this.name + "/" + name + "/" + i).start(() -> work(queue)));
            }
        }

        void offer(int partition, E message) {
            pending.incrementAndGet();
            if (!queues.get(partition).offer(message)) {
                pending.decrementAndGet();
                deadLetters.add(new DeadLetter<>(name, message, 0, "subscription full"));
            }
        }

        private void work(LinkedBlockingQueue<E> queue) {
            while (running) {
                E message;
                try {
                    message = queue.poll(50, TimeUnit.MILLISECONDS);
                } catch (InterruptedException e) {
                    return;
                }
                if (message == null) {
                    continue;
                }
                try {
                    deliver(message);
                } finally {
                    pending.decrementAndGet();
                }
            }
        }

        private void deliver(E message) {
            for (int attempt = 1; attempt <= options.maxAttempts(); attempt++) {
                try {
                    handler.handle(message);
                    return;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    deadLetters.add(new DeadLetter<>(name, message, attempt, "interrupted"));
                    return;
                } catch (Exception e) {
                    if (attempt == options.maxAttempts()) {
                        deadLetters.add(new DeadLetter<>(name, message, attempt, e.getClass().getSimpleName()));
                        return;
                    }
                    if (!pause()) {
                        deadLetters.add(new DeadLetter<>(name, message, attempt, "interrupted"));
                        return;
                    }
                }
            }
        }

        private boolean pause() {
            if (options.retryDelay().isZero()) {
                return true;
            }
            try {
                Thread.sleep(options.retryDelay());
                return true;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public void close() {
            if (!running) {
                return;
            }
            running = false;
            subscriptions.remove(this);
            for (Thread worker : workers) {
                worker.interrupt();
            }
            for (LinkedBlockingQueue<E> queue : queues) {
                pending.addAndGet(-queue.drainTo(new ArrayList<>())); // only what this call removed
            }
        }
    }
}
