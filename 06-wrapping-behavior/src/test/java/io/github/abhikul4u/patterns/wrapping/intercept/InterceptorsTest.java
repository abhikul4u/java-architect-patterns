package io.github.abhikul4u.patterns.wrapping.intercept;

import io.github.abhikul4u.patterns.wrapping.core.MerchantStatements;
import io.github.abhikul4u.patterns.wrapping.core.ReportingDatabase;
import io.github.abhikul4u.patterns.wrapping.core.Statement;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InterceptorsTest {

    private static final ValidationInterceptor VALIDATION = new ValidationInterceptor();
    private static final YearMonth NOVEMBER = YearMonth.of(2026, 11);

    @AfterAll
    static void close() {
        VALIDATION.close();
    }

    @Test
    void interceptorsRunInTheOrderGivenAndUnwindInReverse() {
        List<String> trace = new ArrayList<>();
        Interceptor a = inv -> { trace.add("a in"); Object r = inv.proceed(); trace.add("a out"); return r; };
        Interceptor b = inv -> { trace.add("b in"); Object r = inv.proceed(); trace.add("b out"); return r; };
        MerchantStatements s = Interceptors.wrap(MerchantStatements.class, new ReportingDatabase(), List.of(a, b));
        s.monthly("M100001", NOVEMBER);
        assertThat(trace).containsExactly("a in", "b in", "b out", "a out");
    }

    @Test
    void anInterceptorCanStopTheCallBeforeTheTarget() {
        ReportingDatabase db = new ReportingDatabase();
        MerchantStatements s = Interceptors.wrap(MerchantStatements.class, db,
                List.of(inv -> { throw new IllegalStateException("maintenance window"); }));
        assertThatThrownBy(() -> s.monthly("M100001", NOVEMBER)).hasMessage("maintenance window");
        assertThat(db.queries()).isZero();
    }

    @Test
    void theTargetsOwnExceptionArrivesUnwrapped() {
        MerchantStatements failing = new MerchantStatements() {
            @Override
            public Statement monthly(String merchantId, YearMonth month) {
                throw new IllegalArgumentException("closed account");
            }
        };
        MerchantStatements s = Interceptors.wrap(MerchantStatements.class, failing, List.of(Invocation::proceed));
        // Not InvocationTargetException, not UndeclaredThrowableException: the caller's catch blocks still work.
        assertThatThrownBy(() -> s.monthly("M100001", NOVEMBER))
                .isExactlyInstanceOf(IllegalArgumentException.class).hasMessage("closed account");
    }

    @Test
    void defaultMethodsWorkAndTheirInnerCallsAreIntercepted() {
        List<String> lines = new ArrayList<>();
        MerchantStatements s = Interceptors.wrap(MerchantStatements.class, new ReportingDatabase(),
                List.of(LoggingInterceptor.into(lines)));
        s.quarter("M100001", YearMonth.of(2026, 7));
        // Unlike Spring's class-based self-invocation, "this" inside a default method is the proxy.
        assertThat(lines).hasSize(3).allMatch(l -> l.startsWith("monthly("));
    }

    @Test
    void equalsHashCodeAndToStringBehave() {
        MerchantStatements s = Interceptors.wrap(MerchantStatements.class, new ReportingDatabase(), List.of());
        Set<MerchantStatements> set = new HashSet<>(List.of(s, s));
        assertThat(set).hasSize(1);
        assertThat(s.toString()).startsWith("Intercepted(");
    }

    @Test
    void sensitiveParametersAreMaskedInLogs() {
        List<String> lines = new ArrayList<>();
        MerchantStatements s = Interceptors.wrap(MerchantStatements.class, new ReportingDatabase(),
                List.of(LoggingInterceptor.into(lines)));
        s.monthly("M100001", NOVEMBER);
        assertThat(lines).singleElement().asString()
                .startsWith("monthly(M1*****, 2026-11) ok").doesNotContain("M100001");
    }

    @Test
    void validationRejectsBadArgumentsBeforeTheImplementationRuns() {
        ReportingDatabase db = new ReportingDatabase();
        MerchantStatements s = Interceptors.wrap(MerchantStatements.class, db, List.of(VALIDATION));
        assertThatThrownBy(() -> s.monthly("' OR 1=1 --", NOVEMBER)).isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> s.monthly("M100001", null)).isInstanceOf(ConstraintViolationException.class);
        assertThat(db.queries()).isZero();
        assertThat(s.monthly("M100001", NOVEMBER).merchantId()).isEqualTo("M100001");
    }

    @Test
    void failuresAreLoggedWithTheirTypeAndStillThrown() {
        List<String> lines = new ArrayList<>();
        MerchantStatements s = Interceptors.wrap(MerchantStatements.class, new ReportingDatabase(),
                List.of(LoggingInterceptor.into(lines), VALIDATION));
        assertThatThrownBy(() -> s.monthly("bad", NOVEMBER)).isInstanceOf(ConstraintViolationException.class);
        assertThat(lines).singleElement().asString().contains("ConstraintViolationException");
    }

    @Test
    void onlyInterfacesCanBeWrapped() {
        assertThatThrownBy(() -> Interceptors.wrap(ReportingDatabase.class, new ReportingDatabase(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aRetryingInterceptorRunsTheRestOfTheChainAgainOnEveryAttempt() {
        List<String> trace = new ArrayList<>();
        Interceptor retryOnce = inv -> {
            try {
                return inv.proceed();
            } catch (IllegalStateException e) {
                trace.add("retry");
                return inv.proceed();               // second call on the same invocation
            }
        };
        Interceptor inner = inv -> { trace.add("inner"); return inv.proceed(); };
        int[] calls = {0};
        MerchantStatements flaky = new MerchantStatements() {
            @Override
            public Statement monthly(String merchantId, YearMonth month) {
                if (calls[0]++ == 0) {
                    throw new IllegalStateException("blip");
                }
                return new Statement(merchantId, month, 1, 1);
            }
        };
        MerchantStatements s = Interceptors.wrap(MerchantStatements.class, flaky, List.of(retryOnce, inner));
        s.monthly("M100001", NOVEMBER);
        // With a shared, mutable position the retry would skip "inner" and go straight to the target.
        assertThat(trace).containsExactly("inner", "retry", "inner");
    }
}
