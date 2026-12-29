package io.github.abhikul4u.patterns.sharing.singleton;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SingletonTest {

    @Test
    void enumSingletonHandsOutUniqueIdsAcrossThreads() throws Exception {
        Set<String> ids = ConcurrentHashMap.newKeySet();
        int threads = 16, perThread = 1_000;
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            for (int t = 0; t < threads; t++) {
                pool.submit(() -> {
                    start.await();
                    for (int i = 0; i < perThread; i++) {
                        ids.add(PaymentIdGenerator.INSTANCE.nextId());
                    }
                    return null;
                });
            }
            start.countDown(); // release all threads at once to maximize contention
        }
        assertThat(ids).hasSize(threads * perThread);
    }

    @Test
    void nodeIdIsRequiredAndValidatedSoInstancesCannotCollide() {
        assertThat(PaymentIdGenerator.INSTANCE.nextId()).contains("-7-");
        assertThatThrownBy(() -> PaymentIdGenerator.requireNodeId(null)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> PaymentIdGenerator.requireNodeId("1024")).isInstanceOf(IllegalStateException.class);
        assertThat(PaymentIdGenerator.requireNodeId(" 42 ")).isEqualTo(42);
    }

    @Test
    void enumConstructorCannotBeCalledByReflection() {
        // The JVM refuses to create enum instances reflectively, so there can never be a second one.
        assertThatThrownBy(() -> {
            var ctor = PaymentIdGenerator.class.getDeclaredConstructors()[0];
            ctor.setAccessible(true);
            ctor.newInstance("SECOND", 1);
        }).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void holderIdiomReturnsTheSameCatalog() {
        assertThat(CurrencyCatalog.instance()).isSameAs(CurrencyCatalog.instance());
        assertThat(CurrencyCatalog.instance().supports("INR")).isTrue();
        assertThatThrownBy(() -> CurrencyCatalog.instance().require("XYZ"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void doubleCheckedLockingCreatesOneInstanceAndFirstCallerWins() throws Exception {
        Set<FeatureSwitchboard> seen = ConcurrentHashMap.newKeySet();
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < 8; i++) {
                String env = "env-" + i;
                pool.submit(() -> {
                    start.await();
                    seen.add(FeatureSwitchboard.instance(env));
                    return null;
                });
            }
            start.countDown();
        }
        assertThat(seen).hasSize(1);
        // Hidden behavior worth a test: later arguments are silently ignored.
        assertThat(FeatureSwitchboard.instance("anything-else").environment()).startsWith("env-");
    }
}
