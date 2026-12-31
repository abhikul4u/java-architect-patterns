package io.github.abhikul4u.patterns.telling.spring;

import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Captured;
import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Method;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Spring's application events are Observer inside the container. Which thread a listener runs
 * on, and whether it can roll back the publisher, depends on one annotation. These tests run a
 * real Spring context to show each case.
 */
class SpringEventsTest {

    /** What the listeners saw. */
    static class Recorder {
        final List<String> calls = new CopyOnWriteArrayList<>();
        final CountDownLatch asyncDone = new CountDownLatch(1);
        volatile String asyncThread;
        volatile String syncThread;
        volatile boolean receiptDown;
    }

    /** Three listeners for the same event. Public methods so the async proxy can intercept them. */
    public static class Listeners {
        private final Recorder recorder;

        public Listeners(Recorder recorder) {
            this.recorder = recorder;
        }

        @EventListener
        public void receipt(Captured event) {
            recorder.syncThread = Thread.currentThread().getName();
            recorder.calls.add("receipt");
            if (recorder.receiptDown) {
                throw new IllegalStateException("receipt service down");
            }
        }

        @Async
        @EventListener
        public void analytics(Captured event) {
            recorder.asyncThread = Thread.currentThread().getName();
            recorder.calls.add("analytics");
            recorder.asyncDone.countDown();
        }

        @TransactionalEventListener // phase AFTER_COMMIT by default
        public void merchantWebhook(Captured event) {
            recorder.calls.add("webhook");
        }
    }

    /** Enough of a transaction manager to drive Spring's transaction synchronization, with no database. */
    static class InMemoryTransactions extends AbstractPlatformTransactionManager {
        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
        }
    }

    @Configuration
    @EnableAsync
    @EnableTransactionManagement
    static class Config {
        @Bean
        Recorder recorder() {
            return new Recorder();
        }

        @Bean
        Listeners listeners(Recorder recorder) {
            return new Listeners(recorder);
        }

        @Bean
        PlatformTransactionManager transactionManager() {
            return new InMemoryTransactions();
        }

        @Bean(name = "taskExecutor")
        Executor taskExecutor() {
            return Executors.newVirtualThreadPerTaskExecutor();
        }
    }

    private AnnotationConfigApplicationContext context;
    private ApplicationEventPublisher publisher;
    private Recorder recorder;
    private TransactionTemplate tx;

    @BeforeEach
    void start() {
        context = new AnnotationConfigApplicationContext(Config.class);
        publisher = context;
        recorder = context.getBean(Recorder.class);
        tx = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
    }

    @AfterEach
    void stop() {
        context.close();
    }

    private static Captured captured() {
        return new Captured("evt_cap_pay_1", "pay_1", "M100001", 1_180_00, Method.UPI,
                Instant.parse("2026-12-31T06:00:00Z"));
    }

    @Test
    void aPlainListenerRunsOnThePublishersThreadAndAnAsyncOneDoesNot() throws Exception {
        publisher.publishEvent(captured());

        assertThat(recorder.asyncDone.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(recorder.syncThread).isEqualTo(Thread.currentThread().getName());
        assertThat(recorder.asyncThread).isNotEqualTo(Thread.currentThread().getName());
    }

    @Test
    void anAfterCommitListenerRunsOnlyWhenTheTransactionCommits() throws Exception {
        tx.executeWithoutResult(status -> {
            publisher.publishEvent(captured());
            assertThat(recorder.calls).doesNotContain("webhook"); // not yet: still inside the transaction
        });
        assertThat(recorder.calls).contains("receipt", "webhook");

        recorder.calls.clear();
        tx.executeWithoutResult(status -> {
            publisher.publishEvent(captured());
            status.setRollbackOnly();
        });
        assertThat(recorder.asyncDone.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(recorder.calls).contains("receipt").doesNotContain("webhook");
    }

    @Test
    void anAfterCommitListenerIsSkippedWhenThereIsNoTransaction() throws Exception {
        publisher.publishEvent(captured());

        assertThat(recorder.asyncDone.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(recorder.calls).contains("receipt", "analytics").doesNotContain("webhook");
    }

    @Test
    void aFailingPlainListenerFailsThePublisherAndRollsBackItsTransaction() {
        recorder.receiptDown = true;

        assertThatThrownBy(() -> tx.executeWithoutResult(status -> publisher.publishEvent(captured())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("receipt service down");
        assertThat(recorder.calls).doesNotContain("webhook"); // the payment's transaction rolled back
    }
}
