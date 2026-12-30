package io.github.abhikul4u.patterns.wrapping.selfcall;

import org.aopalliance.intercept.MethodInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;

import java.time.YearMonth;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Real Spring AOP, no container: ProxyFactory builds the same class-based (CGLIB) proxy that
 * Spring Boot builds for a bean with @Transactional, @Cacheable or an aspect.
 */
class SelfInvocationTest {

    private static QuarterlyReport proxied(QuarterlyReport target, AtomicInteger adviceRuns) {
        ProxyFactory factory = new ProxyFactory(target);
        factory.setProxyTargetClass(true);                  // what Spring Boot does by default
        factory.addAdvice((MethodInterceptor) invocation -> {
            adviceRuns.incrementAndGet();
            return invocation.proceed();
        });
        return (QuarterlyReport) factory.getProxy();
    }

    @Test
    void callsFromInsideTheSameObjectSkipTheProxy() {
        AtomicInteger adviceRuns = new AtomicInteger();
        QuarterlyReport target = new QuarterlyReport();
        QuarterlyReport report = proxied(target, adviceRuns);

        report.quarter("M100001", YearMonth.of(2026, 7));

        assertThat(target.monthlyCalls()).isEqualTo(3);     // monthly really ran three times...
        assertThat(adviceRuns).hasValue(1);                  // ...but the advice ran only for quarter()
    }

    @Test
    void callsThroughTheProxyAreAdvised() {
        AtomicInteger adviceRuns = new AtomicInteger();
        QuarterlyReport report = proxied(new QuarterlyReport(), adviceRuns);
        for (int i = 0; i < 3; i++) {
            report.monthly("M100001", YearMonth.of(2026, 7).plusMonths(i));
        }
        assertThat(adviceRuns).hasValue(3);
    }
}
