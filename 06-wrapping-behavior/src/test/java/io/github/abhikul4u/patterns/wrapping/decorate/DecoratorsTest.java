package io.github.abhikul4u.patterns.wrapping.decorate;

import io.github.abhikul4u.patterns.wrapping.core.MerchantStatements;
import io.github.abhikul4u.patterns.wrapping.core.ReportingDatabase;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DecoratorsTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-30T05:00:00Z"), ZoneId.of("Asia/Kolkata"));

    @Test
    void timingCountsEveryCallIncludingFailures() {
        TimedStatements timed = new TimedStatements(new ReportingDatabase());
        timed.monthly("M100001", YearMonth.of(2026, 11));
        timed.quarter("M100001", YearMonth.of(2026, 7));          // the default method calls monthly three times
        assertThat(timed.calls()).isEqualTo(4);
        assertThat(timed.totalNanos()).isPositive();
    }

    @Test
    void closedMonthsAreCachedTheCurrentMonthNever() {
        ReportingDatabase db = new ReportingDatabase();
        CachingStatements cached = new CachingStatements(db, CLOCK);
        for (int i = 0; i < 3; i++) {
            cached.monthly("M100001", YearMonth.of(2026, 11));     // closed: one query
            cached.monthly("M100001", YearMonth.of(2026, 12));     // current: a query every time
        }
        assertThat(db.queries()).isEqualTo(4);
        assertThat(cached.size()).isEqualTo(1);
    }

    @Test
    void theVirtualProxyBuildsNothingUntilRead() {
        ReportingDatabase db = new ReportingDatabase();
        LazyAnnualReport report = new LazyAnnualReport(db, "M100001", Year.of(2025));
        assertThat(report.isBuilt()).isFalse();
        assertThat(db.queries()).isZero();

        assertThat(report.totalPaise()).isPositive();
        report.payments();
        assertThat(db.queries()).isEqualTo(12);                    // built once, read twice
    }

    @Test
    void theVirtualProxyBuildsOnceUnderManyVirtualThreads() throws Exception {
        ReportingDatabase db = new ReportingDatabase();
        LazyAnnualReport report = new LazyAnnualReport(db, "M100001", Year.of(2025));
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<Long>> results = new ArrayList<>();
            for (int i = 0; i < 1_000; i++) {
                results.add(executor.submit(report::totalPaise));
            }
            long first = results.get(0).get();
            for (Future<Long> r : results) {
                assertThat(r.get()).isEqualTo(first);
            }
        }
        assertThat(report.builds()).isEqualTo(1);
        assertThat(db.queries()).isEqualTo(12);
    }

    @Test
    void aHundredSimultaneousMissesCauseOneQuery() throws Exception {
        ReportingDatabase db = new ReportingDatabase();
        CachingStatements cached = new CachingStatements(db, CLOCK);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> all = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                all.add(executor.submit(() -> cached.monthly("M100001", YearMonth.of(2026, 10))));
            }
            for (Future<?> f : all) {
                f.get();
            }
        }
        assertThat(db.queries()).isEqualTo(1);
    }

    @Test
    void aFailedQueryIsNotCached() {
        int[] calls = {0};
        MerchantStatements flaky = (merchantId, month) -> {
            if (calls[0]++ == 0) {
                throw new IllegalStateException("database restarting");
            }
            return new io.github.abhikul4u.patterns.wrapping.core.Statement(merchantId, month, 1, 1);
        };
        CachingStatements cached = new CachingStatements(flaky, CLOCK);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> cached.monthly("M100001", YearMonth.of(2026, 10)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(cached.monthly("M100001", YearMonth.of(2026, 10)).settledPaise()).isEqualTo(1);   // tried again
        assertThat(calls[0]).isEqualTo(2);
    }

    @Test
    void aFailedBuildIsNotKeptAndTheNextReadTriesAgain() {
        int[] calls = {0};
        MerchantStatements flaky = (merchantId, month) -> {
            if (calls[0]++ == 0) {
                throw new IllegalStateException("database restarting");
            }
            return new io.github.abhikul4u.patterns.wrapping.core.Statement(merchantId, month, 1, 1);
        };
        LazyAnnualReport report = new LazyAnnualReport(flaky, "M100001", Year.of(2025));
        org.assertj.core.api.Assertions.assertThatThrownBy(report::totalPaise).isInstanceOf(IllegalStateException.class);
        assertThat(report.isBuilt()).isFalse();
        assertThat(report.builds()).isZero();
        assertThat(report.totalPaise()).isEqualTo(12);
        assertThat(report.builds()).isEqualTo(1);
    }
}
