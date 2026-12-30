package io.github.abhikul4u.patterns.wrapping.decorate;

import io.github.abhikul4u.patterns.wrapping.core.AccessDeniedException;
import io.github.abhikul4u.patterns.wrapping.core.Caller;
import io.github.abhikul4u.patterns.wrapping.core.CurrentCaller;
import io.github.abhikul4u.patterns.wrapping.core.MerchantStatements;
import io.github.abhikul4u.patterns.wrapping.core.ReportingDatabase;
import io.github.abhikul4u.patterns.wrapping.core.Statement;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The same three wrappers, in two orders. One order is a data leak.
 */
class WrapperOrderTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-30T05:00:00Z"), ZoneId.of("Asia/Kolkata"));
    private static final YearMonth NOVEMBER = YearMonth.of(2026, 11);

    @Test
    void cacheOutsideTheAccessCheckLeaksOneMerchantsStatementToAnother() {
        // Wrong: Caching(Authorizing(db)). A cache hit never reaches the access check.
        MerchantStatements wrong = new CachingStatements(new AuthorizingStatements(new ReportingDatabase()), CLOCK);

        CurrentCaller.runAs(Caller.merchant("M100001"), () -> wrong.monthly("M100001", NOVEMBER));
        Statement leaked = CurrentCaller.runAs(Caller.merchant("M200002"), () -> wrong.monthly("M100001", NOVEMBER));

        assertThat(leaked.merchantId()).isEqualTo("M100001");    // merchant M200002 just read M100001's statement
    }

    @Test
    void accessCheckOutsideTheCacheIsSafe() {
        // Right: Authorizing(Caching(Timed(db))). Every call is checked, hit or miss.
        ReportingDatabase db = new ReportingDatabase();
        MerchantStatements right = new AuthorizingStatements(new CachingStatements(new TimedStatements(db), CLOCK));

        CurrentCaller.runAs(Caller.merchant("M100001"), () -> right.monthly("M100001", NOVEMBER));
        assertThatThrownBy(() -> CurrentCaller.runAs(Caller.merchant("M200002"), () -> right.monthly("M100001", NOVEMBER)))
                .isInstanceOf(AccessDeniedException.class);
        CurrentCaller.runAs(Caller.financeAdmin(), () -> right.monthly("M100001", NOVEMBER));
        assertThat(db.queries()).isEqualTo(1);                    // and the cache still did its job
    }

    @Test
    void noCallerMeansNoAccess() {
        MerchantStatements guarded = new AuthorizingStatements(new ReportingDatabase());
        assertThatThrownBy(() -> guarded.monthly("M100001", NOVEMBER)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void theCallerNeverLeaksIntoTheNextRequestOnTheSameThread() {
        CurrentCaller.runAs(Caller.merchant("M100001"), () -> "done");
        assertThat(CurrentCaller.get()).isEmpty();
    }
}
