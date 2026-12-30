package io.github.abhikul4u.patterns.passing.recon;

import io.github.abhikul4u.patterns.passing.pipeline.Dropped;
import io.github.abhikul4u.patterns.passing.pipeline.Filter;
import io.github.abhikul4u.patterns.passing.pipeline.Pipeline;
import io.github.abhikul4u.patterns.passing.pipeline.Result;
import io.github.abhikul4u.patterns.passing.pipeline.Run;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReconciliationTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-30T09:00:00Z"), ZoneOffset.UTC);
    private final Map<String, Long> ledger = Map.of(
            "ORD00000001", 1_250_00L,
            "ORD00000002", 499_00L,
            "ORD00000003", 10_000_00L);

    private final List<String> file = List.of(
            "UTR000000000001,ORD00000001,125000,2026-12-29,SUCCESS",   // 1 matched
            "UTR000000000002,ORD00000002,49900,2026-12-29,FAILED",     // 2 skipped: failed at bank
            "UTR000000000001,ORD00000001,125000,2026-12-29,SUCCESS",   // 3 skipped: duplicate UTR
            "UTR000000000003,ORD00000003,999900,2026-12-29,SUCCESS",   // 4 rejected: amount differs
            "UTR000000000004,ORD00000009,100,2026-12-29,SUCCESS",      // 5 rejected: no such order
            "UTR000000000005,ORD00000002,49900,2027-01-02,SUCCESS",    // 6 rejected: future date
            "UTR000000000006,ORD00000002,4,99,2026-12-29,SUCCESS",     // 7 rejected: 6 fields
            "UTR000000000007,ORD00000002,49900,2026-12-29,SUCCESS");   // 8 matched

    @Test
    void everyLineIsAcceptedOrDroppedWithItsLineNumberAndReason() {
        Run<Matched> run = Reconciliation.forOneFile(clock, ledger).runSequential(file);

        assertThat(run.balanced()).isTrue();
        assertThat(run.read()).isEqualTo(8);
        assertThat(run.accepted()).extracting(Matched::utr).containsExactly("UTR000000000001", "UTR000000000007");
        assertThat(run.skipped()).isEqualTo(2);
        assertThat(run.rejected()).isEqualTo(4);
        assertThat(run.dropped()).extracting(Dropped::line, Dropped::filter, Dropped::reason).containsExactly(
                org.assertj.core.groups.Tuple.tuple(2L, "validate", "failed at bank"),
                org.assertj.core.groups.Tuple.tuple(3L, "dedupe", "duplicate UTR"),
                org.assertj.core.groups.Tuple.tuple(4L, "match", "amount differs from ledger"),
                org.assertj.core.groups.Tuple.tuple(5L, "match", "no such order in ledger"),
                org.assertj.core.groups.Tuple.tuple(6L, "validate", "value date in the future"),
                org.assertj.core.groups.Tuple.tuple(7L, "parse", "expected 5 fields, found 6"));
    }

    @Test
    void theConcurrentRunGivesExactlyTheSameResultInTheSameOrder() throws Exception {
        List<String> big = new ArrayList<>();
        Map<String, Long> bigLedger = new HashMap<>();
        for (int i = 1; i <= 20_000; i++) {
            String order = "ORD%08d".formatted(i);
            bigLedger.put(order, (long) i * 100);
            long amount = i % 97 == 0 ? i * 100L + 1 : i * 100L;          // some mismatches
            String status = i % 31 == 0 ? "FAILED" : "SUCCESS";            // some failures
            int utr = i % 53 == 0 ? i - 1 : i;                             // some UTRs reused for another order
            big.add("UTR%012d,%s,%d,2026-12-29,%s".formatted(utr, order, amount, status));
        }
        Run<Matched> sequential = Reconciliation.forOneFile(clock, bigLedger).runSequential(big);
        Run<Matched> concurrent = Reconciliation.forOneFile(clock, bigLedger).runConcurrent(big, 256);

        assertThat(concurrent.balanced()).isTrue();
        assertThat(concurrent.accepted()).isEqualTo(sequential.accepted());
        assertThat(concurrent.dropped()).isEqualTo(sequential.dropped());
    }

    @Test
    void aStatefulFilterMustNotBeShared() {
        Pipeline<String, Matched> pipeline = Reconciliation.forOneFile(clock, ledger);
        pipeline.runSequential(List.of(file.get(0)));
        // The same pipeline object remembers the UTR from the last file: build one per file.
        assertThat(pipeline.runSequential(List.of(file.get(0))).dropped())
                .extracting(Dropped::reason).containsExactly("duplicate UTR");
    }

    @Test
    void hostileLinesAreRefusedBeforeAnyOtherWork() {
        Run<Matched> run = Reconciliation.forOneFile(clock, ledger).runSequential(List.of(
                "X".repeat(10_000),
                "UTR000000000009,ORD00000001,125000,2026-12-29,SUCCESS\rUTR000000000010,ORD00000002,49900,2026-12-29,SUCCESS",
                "UTR000000000011,ORD00000001,1e5,2026-12-29,SUCCESS",
                "utr-lowercase-0001,ORD00000001,125000,2026-12-29,SUCCESS",
                "UTR000000000012,ORD00000001,125000,2026-07-01,SUCCESS"));

        assertThat(run.accepted()).isEmpty();
        assertThat(run.dropped()).extracting(Dropped::reason).containsExactly(
                "line longer than 256 characters",
                "control character at position 54",
                "amount is not a whole number of paise",
                "UTR format",
                "value date older than 90 days");
    }

    @Test
    void digitsFromOtherScriptsAreRefusedNotParsed() {
        // Long.parseLong("\u0967\u0968\u096B") is 125: Devanagari digits parse as an amount unless refused first.
        Run<Matched> run = Reconciliation.forOneFile(clock, ledger).runSequential(List.of(
                "UTR000000000013,ORD00000001,\u0967\u0968\u096B\u0966\u0966\u0966,2026-12-29,SUCCESS"));
        assertThat(run.dropped()).extracting(Dropped::reason).containsExactly("non-ASCII character at position 29");
    }

    @Test
    void aUtrThatComesBackWithDifferentDetailsIsAConflictNotADuplicate() {
        Run<Matched> run = Reconciliation.forOneFile(clock, ledger).runSequential(List.of(
                "UTR000000000001,ORD00000001,125000,2026-12-29,SUCCESS",
                "UTR000000000001,ORD00000002,49900,2026-12-29,SUCCESS"));
        assertThat(run.dropped()).extracting(Dropped::filter, Dropped::kind, Dropped::reason).containsExactly(
                org.assertj.core.groups.Tuple.tuple("dedupe", Dropped.Kind.REJECTED, "UTR reused with different details"));
    }

    @Test
    void twoPaymentsForOneOrderAreFlagged() {
        Run<Matched> run = Reconciliation.forOneFile(clock, ledger).runSequential(List.of(
                "UTR000000000001,ORD00000001,125000,2026-12-29,SUCCESS",
                "UTR000000000099,ORD00000001,125000,2026-12-29,SUCCESS"));
        assertThat(run.accepted()).hasSize(1);
        assertThat(run.dropped()).extracting(Dropped::line, Dropped::reason)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(2L, "order already matched in this file"));
    }

    @Test
    void datesAreJudgedInIndianTimeNotUtc() {
        // 19:00 UTC on 30 Dec is 00:30 IST on 31 Dec: a payment dated 31 Dec is today, not in the future.
        Clock justAfterMidnightInIndia = Clock.fixed(Instant.parse("2026-12-30T19:00:00Z"), ZoneOffset.UTC);
        Run<Matched> run = Reconciliation.forOneFile(justAfterMidnightInIndia, ledger).runSequential(List.of(
                "UTR000000000001,ORD00000001,125000,2026-12-31,SUCCESS"));
        assertThat(run.accepted()).hasSize(1);
    }

    @Test
    void aFilterThatThrowsRejectsOneItemAndTheRunGoesOn() throws Exception {
        Filter<String, String> flaky = new Filter<>() {
            @Override public String name() { return "flaky"; }
            @Override public Result<String> apply(String s) {
                if (s.equals("bad")) throw new IllegalStateException("boom");
                return Result.ok(s.toUpperCase());
            }
        };
        Pipeline<String, String> pipeline = Pipeline.from(flaky);
        for (Run<String> run : List.of(pipeline.runSequential(List.of("a", "bad", "c")),
                                       pipeline.runConcurrent(List.of("a", "bad", "c"), 1))) {
            assertThat(run.accepted()).containsExactly("A", "C");
            assertThat(run.dropped()).containsExactly(new Dropped(2, "flaky", Dropped.Kind.REJECTED, "filter error: IllegalStateException"));
        }
    }

    @Test
    void aStageThatDiesStopsTheRunInsteadOfHangingIt() {
        Filter<String, String> dies = new Filter<>() {
            @Override public String name() { return "dies"; }
            @Override public Result<String> apply(String s) { throw new StageDied(); }
        };
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 1_000; i++) many.add("x" + i);
        assertThatThrownBy(() -> Pipeline.from(dies).runConcurrent(many, 4))
                .isInstanceOf(IllegalStateException.class)
                .hasRootCauseInstanceOf(StageDied.class);
    }

    /** An Error, not an exception: the filter wrapper does not catch it, so the stage dies. */
    static final class StageDied extends Error {
        private static final long serialVersionUID = 1L;
    }

    @Test
    void filterNamesMustBeUnique() {
        assertThatThrownBy(() -> Pipeline.from(new ParseLine()).then(new ValidateRecord(clock, 90)).then(new DedupeByUtr()).then(new DedupeByUtr()))
                .hasMessageContaining("duplicate filter: dedupe");
    }
}
