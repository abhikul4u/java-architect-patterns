package io.github.abhikul4u.patterns.undo.approval;

import io.github.abhikul4u.patterns.undo.ledger.Command;
import io.github.abhikul4u.patterns.undo.ledger.LedgerService;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Maker-checker for commands. Because a command is data, a risky one can wait in a queue
 * until a second person signs it. Payouts, credits and holds above the threshold wait;
 * reversals always wait. Nobody approves their own command, and every decision is recorded.
 * Approval doesn't bypass the rules: an approved command the ledger refuses (funds gone since,
 * say) is not applied, and the refusal is in the ledger's rejections.
 */
public final class ApprovalQueue {

    public enum Outcome { APPLIED, PENDING }

    public record Decision(String commandId, String decidedBy, boolean approved, String note, Instant at) {}

    private final LedgerService ledger;
    private final long thresholdPaise;
    private final Clock clock;
    private final Map<String, Command> pending = new LinkedHashMap<>();
    private final List<Decision> decisions = new ArrayList<>();

    public ApprovalQueue(LedgerService ledger, long thresholdPaise, Clock clock) {
        if (thresholdPaise <= 0) throw new IllegalArgumentException("threshold must be positive");
        this.ledger = Objects.requireNonNull(ledger);
        this.thresholdPaise = thresholdPaise;
        this.clock = Objects.requireNonNull(clock);
    }

    public synchronized Outcome submit(Command command) {
        if (needsApproval(command)) {
            Command earlier = pending.putIfAbsent(command.commandId(), command);
            if (earlier != null && !earlier.equals(command)) {
                pending.put(command.commandId(), earlier);
                throw new IllegalArgumentException("command id already waiting for a different command");
            }
            return Outcome.PENDING;
        }
        ledger.submit(command);
        return Outcome.APPLIED;
    }

    public synchronized LedgerService.Result approve(String commandId, String approver) {
        Command command = take(commandId, approver);
        decisions.add(new Decision(commandId, approver, true, "", clock.instant()));
        return ledger.submit(command);
    }

    public synchronized void reject(String commandId, String approver, String note) {
        take(commandId, approver);
        decisions.add(new Decision(commandId, approver, false, note, clock.instant()));
    }

    public synchronized List<Command> pending() {
        return List.copyOf(pending.values());
    }

    public synchronized List<Decision> decisions() {
        return List.copyOf(decisions);
    }

    private Command take(String commandId, String approver) {
        Command command = pending.get(commandId);
        if (command == null) throw new IllegalArgumentException("nothing pending with id " + commandId);
        if (approver == null || approver.isBlank()) throw new IllegalArgumentException("approver is required");
        if (approver.equals(command.requestedBy())) throw new IllegalArgumentException("nobody approves their own command");
        pending.remove(commandId);
        return command;
    }

    private boolean needsApproval(Command command) {
        return switch (command) {
            case Command.Credit c -> c.paise() > thresholdPaise;
            case Command.Debit d -> d.paise() > thresholdPaise;
            case Command.PlaceHold h -> h.paise() > thresholdPaise;
            case Command.ReleaseHold r -> false;
            case Command.Reverse r -> true;
        };
    }
}
