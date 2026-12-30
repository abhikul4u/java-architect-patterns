package io.github.abhikul4u.patterns.passing.pipeline;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Pipes and Filters. Filters are joined with {@link #then}, type-checked at compile time.
 * The same pipeline runs in one thread ({@link #runSequential}) or with one virtual thread
 * per filter joined by bounded queues ({@link #runConcurrent}), which gives back-pressure
 * and keeps the input order. A filter that throws rejects that one item; the run goes on.
 */
public final class Pipeline<I, O> {

    private final List<Filter<?, ?>> filters;

    private Pipeline(List<Filter<?, ?>> filters) {
        this.filters = filters;
    }

    public static <I, O> Pipeline<I, O> from(Filter<I, O> first) {
        return new Pipeline<>(List.of(checked(first, Set.of())));
    }

    public <N> Pipeline<I, N> then(Filter<? super O, N> next) {
        Set<String> names = new HashSet<>(names());
        List<Filter<?, ?>> longer = new ArrayList<>(filters);
        longer.add(checked(next, names));
        return new Pipeline<>(List.copyOf(longer));
    }

    public List<String> names() {
        return filters.stream().map(Filter::name).toList();
    }

    public Run<O> runSequential(List<? extends I> inputs) {
        Objects.requireNonNull(inputs, "inputs");
        List<O> accepted = new ArrayList<>();
        List<Dropped> dropped = new ArrayList<>();
        long line = 0;
        for (I input : inputs) {
            line++;
            Object value = input;
            boolean kept = true;
            for (Filter<?, ?> filter : filters) {
                Result<?> result = applyOne(filter, value);
                if (result instanceof Result.Ok<?> ok) {
                    value = ok.value();
                } else {
                    dropped.add(drop(line, filter, result));
                    kept = false;
                    break;
                }
            }
            if (kept) accepted.add(cast(value));
        }
        return new Run<>(line, accepted, dropped);
    }

    public Run<O> runConcurrent(List<? extends I> inputs, int capacity) throws InterruptedException {
        Objects.requireNonNull(inputs, "inputs");
        if (capacity < 1) throw new IllegalArgumentException("capacity must be at least 1");
        int n = filters.size();
        List<BlockingQueue<Msg>> pipes = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; i++) pipes.add(new ArrayBlockingQueue<>(capacity));
        Queue<Dropped> dropped = new ConcurrentLinkedQueue<>();
        List<O> accepted = new ArrayList<>();

        ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();
        try {
            List<Future<?>> tasks = new ArrayList<>(n + 1);
            tasks.add(pool.submit(() -> {
                long line = 0;
                for (I input : inputs) pipes.get(0).put(new Msg(++line, input));
                pipes.get(0).put(Msg.END);
                return null;
            }));
            for (int i = 0; i < n; i++) {
                Filter<?, ?> filter = filters.get(i);
                BlockingQueue<Msg> in = pipes.get(i);
                BlockingQueue<Msg> out = pipes.get(i + 1);
                tasks.add(pool.submit(() -> {
                    while (true) {
                        Msg msg = in.take();
                        if (msg == Msg.END) {
                            out.put(Msg.END);
                            return null;
                        }
                        Result<?> result = applyOne(filter, msg.value());
                        if (result instanceof Result.Ok<?> ok) out.put(new Msg(msg.line(), ok.value()));
                        else dropped.add(drop(msg.line(), filter, result));
                    }
                }));
            }
            BlockingQueue<Msg> last = pipes.get(n);
            while (true) {
                Msg msg = last.poll(50, TimeUnit.MILLISECONDS);
                if (msg == null) {
                    failIfAnyFailed(tasks);
                    continue;
                }
                if (msg == Msg.END) break;
                accepted.add(cast(msg.value()));
            }
            failIfAnyFailed(tasks);
        } finally {
            // On failure or interruption, wake every stage blocked on a queue so none is left behind.
            pool.shutdownNow();
            pool.awaitTermination(10, TimeUnit.SECONDS);
        }
        List<Dropped> sorted = new ArrayList<>(dropped);
        sorted.sort(Comparator.comparingLong(Dropped::line));
        return new Run<>(inputs.size(), accepted, sorted);
    }

    private record Msg(long line, Object value) {
        static final Msg END = new Msg(-1, null);
    }

    private static void failIfAnyFailed(List<Future<?>> tasks) throws InterruptedException {
        for (Future<?> task : tasks) {
            if (task.isDone()) {
                try {
                    task.get();
                } catch (ExecutionException e) {
                    throw new IllegalStateException("a pipeline stage failed", e.getCause());
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static Result<?> applyOne(Filter<?, ?> filter, Object value) {
        try {
            return Objects.requireNonNull(((Filter<Object, ?>) filter).apply(value), "filter returned null");
        } catch (RuntimeException e) {
            return Result.reject("filter error: " + e.getClass().getSimpleName());
        }
    }

    private static Dropped drop(long line, Filter<?, ?> filter, Result<?> result) {
        return switch (result) {
            case Result.Skip<?> skip -> new Dropped(line, filter.name(), Dropped.Kind.SKIPPED, skip.reason());
            case Result.Reject<?> reject -> new Dropped(line, filter.name(), Dropped.Kind.REJECTED, reject.reason());
            case Result.Ok<?> ok -> throw new IllegalArgumentException("not a drop");
        };
    }

    private static <F extends Filter<?, ?>> F checked(F filter, Set<String> taken) {
        Objects.requireNonNull(filter, "filter");
        if (filter.name() == null || filter.name().isBlank()) throw new IllegalArgumentException("every filter needs a name");
        if (taken.contains(filter.name())) throw new IllegalArgumentException("duplicate filter: " + filter.name());
        return filter;
    }

    @SuppressWarnings("unchecked")
    private O cast(Object value) {
        return (O) value;
    }
}
