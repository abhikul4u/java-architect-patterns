package io.github.abhikul4u.patterns.benchmarks.passing;

import io.github.abhikul4u.patterns.passing.chain.AmountLimitCheck;
import io.github.abhikul4u.patterns.passing.chain.BlocklistCheck;
import io.github.abhikul4u.patterns.passing.chain.Decision;
import io.github.abhikul4u.patterns.passing.chain.MerchantStatusCheck;
import io.github.abhikul4u.patterns.passing.chain.PaymentRequest;
import io.github.abhikul4u.patterns.passing.chain.RiskChain;
import io.github.abhikul4u.patterns.passing.chain.RiskCheck;
import io.github.abhikul4u.patterns.passing.chain.classic.LinkedCheck;
import io.github.abhikul4u.patterns.passing.pipeline.Filter;
import io.github.abhikul4u.patterns.passing.pipeline.Pipeline;
import io.github.abhikul4u.patterns.passing.pipeline.Result;
import io.github.abhikul4u.patterns.passing.pipeline.Run;
import io.github.abhikul4u.patterns.passing.recon.BankRecord;
import io.github.abhikul4u.patterns.passing.recon.Matched;
import io.github.abhikul4u.patterns.passing.recon.Reconciliation;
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
import org.openjdk.jmh.infra.Blackhole;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Claims in post 9. (1) What the list-based risk chain costs per payment against the classic
 * linked chain and a hand-written if/else, over 1,024 payments. (2) Order: a check costing
 * about half a microsecond placed before or after a cheap check that stops half the payments.
 * (3) A 10,000-line reconciliation file through the pipeline in one thread, with one virtual
 * thread per filter, and as one hand-written loop. (4) The same file when two filters do
 * real CPU work, where a thread per filter can use more than one core.
 */
@BenchmarkMode(Mode.AverageTime)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class PassingBenchmark {

    private static final int PAYMENTS = 1_024;
    private static final int LINES = 10_000;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-30T09:00:00Z"), ZoneOffset.UTC);

    private final PaymentRequest[] payments = new PaymentRequest[PAYMENTS];
    private final Set<String> suspended = Set.of("M999999");
    private final Set<String> blocked = new java.util.HashSet<>();
    private final Map<String, Long> limits = Map.of("JEWELLERY", 2_00_000_00L);
    private RiskChain listChain;
    private LinkedCheck linkedChain;
    private RiskChain expensiveFirst;
    private RiskChain cheapFirst;

    private List<String> file;
    private Map<String, Long> ledger;

    /** Stands in for a check that calls a scoring model or does heavy work: about half a microsecond of CPU. */
    static final class DeviceScore implements RiskCheck {
        @Override public String name() { return "device-score"; }
        @Override public Optional<Decision.Stop> check(PaymentRequest p) {
            Blackhole.consumeCPU(250);
            return Optional.empty();
        }
    }

    /** A filter that burns CPU, standing in for heavy parsing or matching. */
    static final class Busy<T> implements Filter<T, T> {
        private final String name;
        Busy(String name) { this.name = name; }
        @Override public String name() { return name; }
        @Override public Result<T> apply(T input) {
            Blackhole.consumeCPU(500);
            return Result.ok(input);
        }
    }

    @Setup
    public void setUp() {
        for (int i = 0; i < PAYMENTS; i++) {
            String payer = "U" + i;
            if (i % 2 == 0) blocked.add(payer);                    // half are stopped by the blocklist
            String category = i % 3 == 0 ? "JEWELLERY" : "GROCERY";
            payments[i] = new PaymentRequest("P" + i, "M100001", payer, category, 100_00L + i * 997L);
        }
        RiskCheck merchant = new MerchantStatusCheck(() -> suspended);
        RiskCheck amount = new AmountLimitCheck(limits, 50_000_00L);
        RiskCheck blocklist = new BlocklistCheck(() -> blocked);
        listChain = RiskChain.of("bench", List.of(merchant, amount, blocklist));
        linkedChain = LinkedCheck.of(merchant);
        linkedChain.then(LinkedCheck.of(amount)).then(LinkedCheck.of(blocklist));
        expensiveFirst = RiskChain.of("bench", List.of(new DeviceScore(), blocklist));
        cheapFirst = RiskChain.of("bench", List.of(blocklist, new DeviceScore()));

        file = new ArrayList<>(LINES);
        ledger = new HashMap<>();
        for (int i = 1; i <= LINES; i++) {
            String order = "ORD%08d".formatted(i);
            ledger.put(order, i * 100L);
            long amountPaise = i % 97 == 0 ? i * 100L + 1 : i * 100L;
            String status = i % 31 == 0 ? "FAILED" : "SUCCESS";
            file.add("UTR%012d,%s,%d,2026-12-29,%s".formatted(i, order, amountPaise, status));
        }
    }

    // (1) Chain styles, 1,024 payments per call.

    @Benchmark @OutputTimeUnit(TimeUnit.NANOSECONDS)
    public void chainList(Blackhole bh) {
        for (PaymentRequest p : payments) bh.consume(listChain.decide(p));
    }

    @Benchmark @OutputTimeUnit(TimeUnit.NANOSECONDS)
    public void chainLinked(Blackhole bh) {
        for (PaymentRequest p : payments) bh.consume(linkedChain.handle(p));
    }

    @Benchmark @OutputTimeUnit(TimeUnit.NANOSECONDS)
    public void chainIfElse(Blackhole bh) {
        for (PaymentRequest p : payments) {
            Decision d;
            if (suspended.contains(p.merchantId())) d = new Decision.Decline("merchant suspended");
            else if (p.amountPaise() > limits.getOrDefault(p.merchantCategory(), 50_000_00L)) d = new Decision.Decline("amount over category limit");
            else if (blocked.contains(p.payerId())) d = new Decision.Decline("payer blocked");
            else d = new Decision.Allow();
            bh.consume(d);
        }
    }

    // (2) Order, 1,024 payments per call.

    @Benchmark @OutputTimeUnit(TimeUnit.NANOSECONDS)
    public void orderExpensiveFirst(Blackhole bh) {
        for (PaymentRequest p : payments) bh.consume(expensiveFirst.decide(p));
    }

    @Benchmark @OutputTimeUnit(TimeUnit.NANOSECONDS)
    public void orderCheapFirst(Blackhole bh) {
        for (PaymentRequest p : payments) bh.consume(cheapFirst.decide(p));
    }

    // (3) A 10,000-line file.

    @Benchmark @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Run<Matched> fileSequential() {
        return Reconciliation.forOneFile(CLOCK, ledger).runSequential(file);
    }

    @Benchmark @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Run<Matched> fileConcurrent() throws InterruptedException {
        return Reconciliation.forOneFile(CLOCK, ledger).runConcurrent(file, 256);
    }

    @Benchmark @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public int fileHandWrittenLoop() {
        // Most of the same rules in one loop, with no drop list: the floor. Not used in production code.
        Set<String> seen = new java.util.HashSet<>();
        int matched = 0;
        for (String line : file) {
            String[] f = line.split(",", -1);
            if (f.length != 5 || !f[4].equals("SUCCESS")) continue;
            if (!seen.add(f[0])) continue;
            Long expected = ledger.get(f[1]);
            if (expected != null && expected == Long.parseLong(f[2]) && !java.time.LocalDate.parse(f[3]).isAfter(java.time.LocalDate.now(CLOCK))) matched++;
        }
        return matched;
    }

    // (4) Two CPU-heavy filters.

    private Pipeline<String, Matched> heavy() {
        return Pipeline.<String, String>from(new Busy<>("busy-before"))
                .then(new io.github.abhikul4u.patterns.passing.recon.ParseLine())
                .then(new io.github.abhikul4u.patterns.passing.recon.ValidateRecord(CLOCK, 90))
                .then(new Busy<BankRecord>("busy-after"))
                .then(new io.github.abhikul4u.patterns.passing.recon.MatchLedger(ledger));
    }

    @Benchmark @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Run<Matched> heavySequential() {
        return heavy().runSequential(file);
    }

    @Benchmark @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Run<Matched> heavyConcurrent() throws InterruptedException {
        return heavy().runConcurrent(file, 256);
    }
}
