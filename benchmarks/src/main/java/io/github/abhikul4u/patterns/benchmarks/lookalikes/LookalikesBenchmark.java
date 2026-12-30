package io.github.abhikul4u.patterns.benchmarks.lookalikes;

import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState;
import io.github.abhikul4u.patterns.lookalikes.state.Transitions;
import io.github.abhikul4u.patterns.lookalikes.state.classic.PaymentContext;
import io.github.abhikul4u.patterns.lookalikes.template.CsvBankFile;
import io.github.abhikul4u.patterns.lookalikes.template.CsvFormat;
import io.github.abhikul4u.patterns.lookalikes.template.SettlementBatch;
import io.github.abhikul4u.patterns.lookalikes.template.SettlementFile;
import io.github.abhikul4u.patterns.lookalikes.template.SettlementFileWriter;
import io.github.abhikul4u.patterns.lookalikes.template.SettlementLine;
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

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Claims in post 8. (1) What a Strategy call costs when one call site sees one, two or four
 * implementations: HotSpot can inline one or two receiver types at a call site, and falls back to a
 * virtual call beyond that. (2) The same four types through a sealed {@code switch}. (3) The payment
 * lifecycle as a pattern-matching function and as classic State objects. (4) A 1,000-line settlement
 * file written by the Template Method and by composition. Each dispatch benchmark prices 1,024 payments.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class LookalikesBenchmark {

    interface Rate {
        long fee(long amountPaise);
    }

    static final class R1 implements Rate { public long fee(long a) { return a * 190 / 10_000; } }
    static final class R2 implements Rate { public long fee(long a) { return a * 175 / 10_000; } }
    static final class R3 implements Rate { public long fee(long a) { return a * 160 / 10_000; } }
    static final class R4 implements Rate { public long fee(long a) { return a * 120 / 10_000; } }

    sealed interface SealedRate permits S1, S2, S3, S4 { }
    record S1() implements SealedRate { }
    record S2() implements SealedRate { }
    record S3() implements SealedRate { }
    record S4() implements SealedRate { }

    private static final int N = 1_024;
    private final Rate[] mono = new Rate[N];
    private final Rate[] bi = new Rate[N];
    private final Rate[] mega = new Rate[N];
    private final SealedRate[] sealedMega = new SealedRate[N];
    private final long[] amounts = new long[N];

    private SettlementBatch batch;
    private final CsvBankFile template = new CsvBankFile();
    private final SettlementFileWriter writer = new SettlementFileWriter();
    private final CsvFormat format = new CsvFormat();

    @Setup
    public void setUp() {
        Rate[] four = {new R1(), new R2(), new R3(), new R4()};
        SealedRate[] sealedFour = {new S1(), new S2(), new S3(), new S4()};
        for (int i = 0; i < N; i++) {
            mono[i] = four[0];
            bi[i] = four[i % 2];
            mega[i] = four[i % 4];
            sealedMega[i] = sealedFour[i % 4];
            amounts[i] = 1_000_00 + i;
        }
        List<SettlementLine> lines = new ArrayList<>();
        long total = 0;
        for (int i = 0; i < 1_000; i++) {
            long amount = 10_000_00L + i;
            lines.add(new SettlementLine("L" + i, "M" + (100_000 + i), "Merchant " + i, "0011223344" + (10 + i % 90), amount));
            total += amount;
        }
        batch = new SettlementBatch("B-1", LocalDate.of(2026, 12, 30), total, lines);
    }

    private long sum(Rate[] rates) {
        long total = 0;
        for (int i = 0; i < N; i++) {
            total += rates[i].fee(amounts[i]);
        }
        return total;
    }

    @Benchmark
    public long strategyOneTypeAtTheCallSite() {
        return sum(mono);
    }

    @Benchmark
    public long strategyTwoTypesAtTheCallSite() {
        return sum(bi);
    }

    @Benchmark
    public long strategyFourTypesAtTheCallSite() {
        return sum(mega);
    }

    @Benchmark
    public long sealedSwitchFourTypes() {
        long total = 0;
        for (int i = 0; i < N; i++) {
            long a = amounts[i];
            total += switch (sealedMega[i]) {
                case S1 s -> a * 190 / 10_000;
                case S2 s -> a * 175 / 10_000;
                case S3 s -> a * 160 / 10_000;
                case S4 s -> a * 120 / 10_000;
            };
        }
        return total;
    }

    // Inputs come from non-final fields, so the JIT can't fold the whole lifecycle into a constant.
    private long amount = 1_000_00;
    private long firstRefund = 300_00;
    private String authCode = "A1";

    @Benchmark
    public PaymentState lifecycleByPatternSwitch() {
        PaymentState s = new PaymentState.Created(amount);
        s = Transitions.apply(s, new PaymentEvent.Authorize(authCode));
        s = Transitions.apply(s, new PaymentEvent.Capture(amount));
        s = Transitions.apply(s, new PaymentEvent.Refund(firstRefund));
        return Transitions.apply(s, new PaymentEvent.Refund(amount - firstRefund));
    }

    @Benchmark
    public long lifecycleByClassicStateObjects() {
        PaymentContext c = new PaymentContext(amount);
        c.authorize(authCode);
        c.capture(amount);
        c.refund(firstRefund);
        c.refund(amount - firstRefund);
        return c.refundedPaise();
    }

    @Benchmark
    public SettlementFile fileByTemplateMethod() {
        return template.write(batch);
    }

    @Benchmark
    public SettlementFile fileByComposition() {
        return writer.write(batch, format);
    }
}
