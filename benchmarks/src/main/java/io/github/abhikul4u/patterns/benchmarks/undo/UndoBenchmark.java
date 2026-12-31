package io.github.abhikul4u.patterns.benchmarks.undo;

import io.github.abhikul4u.patterns.undo.classic.RateCard;
import io.github.abhikul4u.patterns.undo.classic.RateEdits;
import io.github.abhikul4u.patterns.undo.editor.History;
import io.github.abhikul4u.patterns.undo.editor.PayoutSchedule;
import io.github.abhikul4u.patterns.undo.editor.SettingsEditor;
import io.github.abhikul4u.patterns.undo.editor.SettlementSettings;
import io.github.abhikul4u.patterns.undo.ledger.Books;
import io.github.abhikul4u.patterns.undo.ledger.Command;
import io.github.abhikul4u.patterns.undo.ledger.LedgerService;
import io.github.abhikul4u.patterns.undo.ledger.LoggedCommand;
import io.github.abhikul4u.patterns.undo.ledger.Snapshot;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Claims in post 10. (1) Recovering a ledger of 100,000 commands from the full log, against a
 * snapshot taken 1,000 commands before the end plus the tail; and what the snapshot itself
 * costs to take. (2) One command through the ledger service. (3) Undo on small immutable
 * settings, where a memento is a reference; on a 10,000-entry mutable rate card by full
 * snapshot; and on the same card by a command that remembers one value.
 */
@BenchmarkMode(Mode.AverageTime)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class UndoBenchmark {

    private static final int COMMANDS = 100_000;
    private static final int MERCHANTS = 1_000;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-31T05:00:00Z"), ZoneOffset.UTC);

    private LedgerService ledger;
    private List<LoggedCommand> fullLog;
    private Snapshot lateSnapshot;
    private List<LoggedCommand> tail;

    private LedgerService serviceForSubmit;
    private long submitCounter;

    private SettingsEditor editor;
    private History history;
    private RateCard snapshotCard;
    private RateCard commandCard;
    private RateEdits edits;

    @Setup
    public void setUp() {
        ledger = new LedgerService(CLOCK, e -> {});
        for (int i = 0; i < COMMANDS; i++) {
            String merchant = "M" + (100_000 + i % MERCHANTS);
            Command c = switch ((i / MERCHANTS) % 5) { // each merchant sees credit, credit, credit, payout, hold
                case 0, 1, 2 -> new Command.Credit("C" + i, merchant, 10_000_00, "settlement", "job");
                case 3 -> new Command.Debit("D" + i, merchant, 5_000_00, "payout", "job");
                default -> new Command.PlaceHold("H" + i, merchant, "h" + i, 1_00, "risk", "risk");
            };
            ledger.submit(c);
            if (i == COMMANDS - 1_001) lateSnapshot = ledger.snapshot();
        }
        fullLog = ledger.logAfter(0);
        tail = ledger.logAfter(lateSnapshot.sequence());
        serviceForSubmit = new LedgerService(CLOCK, e -> {});

        editor = new SettingsEditor(new SettlementSettings(PayoutSchedule.DAILY, 100_00, "tok_8f3k2m9q", 0));
        history = new History(editor, 50);
        snapshotCard = new RateCard();
        commandCard = new RateCard();
        for (int i = 0; i < 10_000; i++) {
            snapshotCard.set("C" + i, i % 1_000);
            commandCard.set("C" + i, i % 1_000);
        }
        edits = new RateEdits(commandCard);
    }

    // (1) Recovery.

    @Benchmark @OutputTimeUnit(TimeUnit.MILLISECONDS)
    public Books recoverFromFullLog() {
        return LedgerService.recover(Snapshot.EMPTY, fullLog);
    }

    @Benchmark @OutputTimeUnit(TimeUnit.MILLISECONDS)
    public Books recoverFromSnapshotAndTail() {
        return LedgerService.recover(lateSnapshot, tail);
    }

    @Benchmark @OutputTimeUnit(TimeUnit.MILLISECONDS)
    public Snapshot takeSnapshot() {
        return ledger.snapshot();
    }

    // (2) One command, live. Each call is a new id, so it is applied, not a duplicate. The service is
    // replaced every 100,000 calls, which adds a small, amortized cost.

    @Benchmark @OutputTimeUnit(TimeUnit.NANOSECONDS)
    public LedgerService.Result submitOneCredit() {
        long n = ++submitCounter;
        if (n % 100_000 == 0) serviceForSubmit = new LedgerService(CLOCK, e -> {}); // keep the log from growing without limit
        return serviceForSubmit.submit(new Command.Credit("B" + n, "M" + (n % MERCHANTS), 1_00, "settlement", "job"));
    }

    // (3) Undo, three ways.

    @Benchmark @OutputTimeUnit(TimeUnit.NANOSECONDS)
    public boolean undoImmutableSettings() {
        history.edit(s -> s.withReserve(s.reservePercent() == 0 ? 5 : 0));
        return history.undo();
    }

    @Benchmark @OutputTimeUnit(TimeUnit.NANOSECONDS)
    public Integer undoRateCardBySnapshot() {
        RateCard.Snapshot before = snapshotCard.snapshot();
        snapshotCard.set("C42", 999);
        snapshotCard.restore(before);
        return snapshotCard.rate("C42");
    }

    @Benchmark @OutputTimeUnit(TimeUnit.NANOSECONDS)
    public Integer undoRateCardByCommand() {
        edits.apply(new RateEdits.SetRate("C42", 999));
        edits.undo();
        return commandCard.rate("C42");
    }
}
