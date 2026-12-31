package io.github.abhikul4u.patterns.undo.ledger;

import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The invoker. It applies commands one at a time, appends each applied command to the log
 * and its side effects to the outbox in the same step, and treats a retried command id as a
 * duplicate rather than a second payment. Rejections are kept for audit. Effects are sent by a
 * separate sender, which reads {@link #pendingEffects()} and calls {@link #markSent} after each
 * one is delivered, so a failure while sending never loses an effect or undoes the change.
 */
public final class LedgerService {

    public enum Status { APPLIED, DUPLICATE }

    public record Result(Status status, long sequence, List<Effect> effects) {
        public Result { effects = List.copyOf(effects); }
    }

    private final Clock clock;
    private final Books books = new Books();
    private final List<LoggedCommand> log = new ArrayList<>();
    private final Map<String, LoggedCommand> byId = new HashMap<>();
    private final List<Rejection> rejections = new ArrayList<>();
    // In production: an outbox table, written in the same transaction as the log row.
    private final List<OutboxEntry> outbox = new ArrayList<>();

    public LedgerService(Clock clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    public synchronized Result submit(Command command) {
        Objects.requireNonNull(command, "command");
        LoggedCommand earlier = byId.get(command.commandId());
        if (earlier != null) {
            if (earlier.command().equals(command)) return new Result(Status.DUPLICATE, earlier.sequence(), List.of());
            String reason = "command id reused for a different command: " + command.commandId();
            rejections.add(new Rejection(clock.instant(), command, reason));
            throw new CommandRejected(reason);
        }
        List<Effect> effects;
        try {
            effects = Ledger.apply(books, command);
        } catch (CommandRejected e) {
            rejections.add(new Rejection(clock.instant(), command, e.getMessage()));
            throw e;
        }
        LoggedCommand logged = new LoggedCommand(log.size() + 1L, clock.instant(), command);
        log.add(logged);
        byId.put(command.commandId(), logged);
        for (Effect effect : effects) outbox.add(new OutboxEntry(logged.sequence(), effect));
        return new Result(Status.APPLIED, logged.sequence(), effects);
    }

    /** Effects not yet confirmed as sent, oldest first. */
    public synchronized List<OutboxEntry> pendingEffects() {
        return List.copyOf(outbox);
    }

    /** Called by the sender after the receiver has confirmed an effect. */
    public synchronized void markSent(OutboxEntry entry) {
        if (!outbox.remove(entry)) throw new IllegalArgumentException("not pending: " + entry);
    }

    public synchronized Account account(String merchantId) {
        return books.account(merchantId);
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(log.size(), books);
    }

    public synchronized List<LoggedCommand> logAfter(long sequence) {
        if (sequence < 0 || sequence > log.size()) throw new IllegalArgumentException("no such sequence: " + sequence);
        return List.copyOf(log.subList((int) sequence, log.size()));
    }

    public synchronized List<Rejection> rejections() {
        return List.copyOf(rejections);
    }

    /** A copy of the live books, for comparison in tests and checks. */
    public synchronized Books books() {
        return books.copy();
    }

    /**
     * Rebuilds the books from a snapshot and the commands logged after it. The same rules run
     * as live, and the effects they return are dropped: replaying a payout must not pay twice.
     * The outbox is not rebuilt; in production it is its own table and survives a restart.
     */
    public static Books recover(Snapshot snapshot, List<LoggedCommand> tail) {
        Books books = snapshot.restore();
        long expected = snapshot.sequence() + 1;
        for (LoggedCommand logged : tail) {
            if (logged.sequence() != expected) {
                throw new IllegalStateException("log gap: expected " + expected + ", found " + logged.sequence());
            }
            Ledger.apply(books, logged.command());
            expected++;
        }
        return books;
    }
}
