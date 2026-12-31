package io.github.abhikul4u.patterns.telling.pubsub;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TopicTest {

    /** A message: the merchant is the key, and seq numbers that merchant's messages. */
    record Msg(String id, String merchant, int seq) {
    }

    private static final Topic.Options OPTIONS = new Topic.Options(4, 10_000, 3, Duration.ZERO);
    private final List<Topic<Msg>> topics = new ArrayList<>();

    private Topic<Msg> topic(Topic.Options options) {
        Topic<Msg> t = new Topic<>("payments", Msg::merchant, options);
        topics.add(t);
        return t;
    }

    @AfterEach
    void close() {
        topics.forEach(Topic::close);
    }

    @Test
    void everySubscriptionGetsItsOwnCopy() throws Exception {
        Topic<Msg> topic = topic(OPTIONS);
        List<String> webhook = new CopyOnWriteArrayList<>();
        List<String> loyalty = new CopyOnWriteArrayList<>();
        topic.subscribe("webhook", m -> webhook.add(m.id()));
        topic.subscribe("loyalty", m -> loyalty.add(m.id()));

        for (int i = 0; i < 100; i++) {
            topic.publish(new Msg("e" + i, "M" + (100_000 + i % 7), i));
        }

        assertThat(topic.awaitIdle(Duration.ofSeconds(5))).isTrue();
        assertThat(webhook).hasSize(100).doesNotHaveDuplicates();
        assertThat(loyalty).hasSize(100).containsExactlyInAnyOrderElementsOf(webhook);
    }

    @Test
    void messagesForOneKeyArriveInOrderEvenWithManyPublishers() throws Exception {
        Topic<Msg> topic = topic(OPTIONS);
        Map<String, List<Integer>> seen = new ConcurrentHashMap<>();
        topic.subscribe("ledger-view", m -> seen.computeIfAbsent(m.merchant(), k -> new CopyOnWriteArrayList<>()).add(m.seq()));

        List<Thread> publishers = new ArrayList<>();
        for (int merchant = 0; merchant < 40; merchant++) {
            String key = "M" + (100_000 + merchant);
            publishers.add(Thread.ofVirtual().start(() -> {
                for (int seq = 0; seq < 250; seq++) {
                    topic.publish(new Msg(key + "-" + seq, key, seq)); // each merchant's messages from one thread, in order
                }
            }));
        }
        for (Thread t : publishers) {
            t.join();
        }

        assertThat(topic.awaitIdle(Duration.ofSeconds(10))).isTrue();
        assertThat(seen).hasSize(40);
        seen.values().forEach(seqs -> assertThat(seqs).isSorted().hasSize(250));
    }

    @Test
    void aFailureIsRetriedAndAPoisonMessageIsSetAsideWithoutBlockingTheRest() throws Exception {
        Topic<Msg> topic = topic(OPTIONS);
        AtomicInteger flakyCalls = new AtomicInteger();
        List<String> done = new CopyOnWriteArrayList<>();
        topic.subscribe("receipts", m -> {
            if (m.id().equals("flaky") && flakyCalls.incrementAndGet() < 3) {
                throw new java.io.IOException("SMS gateway timed out");
            }
            if (m.id().equals("poison")) {
                throw new IllegalArgumentException("cannot parse");
            }
            done.add(m.id());
        });

        topic.publish(new Msg("flaky", "M100001", 1));
        topic.publish(new Msg("poison", "M100001", 2));
        topic.publish(new Msg("after", "M100001", 3));

        assertThat(topic.awaitIdle(Duration.ofSeconds(5))).isTrue();
        assertThat(done).containsExactly("flaky", "after");
        assertThat(flakyCalls.get()).isEqualTo(3);
        assertThat(topic.deadLetters()).singleElement().satisfies(d -> {
            assertThat(d.subscription()).isEqualTo("receipts");
            assertThat(d.message().id()).isEqualTo("poison");
            assertThat(d.attempts()).isEqualTo(3);
            assertThat(d.reason()).isEqualTo("IllegalArgumentException");
        });
    }

    @Test
    void aSlowSubscriberSlowsNobodyElse() throws Exception {
        Topic<Msg> topic = topic(OPTIONS);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch fastDone = new CountDownLatch(50);
        topic.subscribe("analytics", m -> release.await(10, TimeUnit.SECONDS));
        topic.subscribe("webhook", m -> fastDone.countDown());

        long start = System.nanoTime();
        for (int i = 0; i < 50; i++) {
            topic.publish(new Msg("e" + i, "M100001", i));
        }
        long publishMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

        assertThat(fastDone.await(5, TimeUnit.SECONDS)).isTrue(); // the webhook got everything while analytics was stuck
        assertThat(publishMillis).isLessThan(1_000);
        release.countDown();
        assertThat(topic.awaitIdle(Duration.ofSeconds(5))).isTrue();
    }

    @Test
    void aFullSubscriptionIsRecordedNotSilentlyDropped() throws Exception {
        Topic<Msg> topic = topic(new Topic.Options(1, 2, 1, Duration.ZERO));
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch started = new CountDownLatch(1);
        topic.subscribe("slow", m -> {
            started.countDown();
            release.await(10, TimeUnit.SECONDS);
        });

        topic.publish(new Msg("e0", "M100001", 0));
        assertThat(started.await(5, TimeUnit.SECONDS)).isTrue(); // e0 is being handled; the queue holds 2 more
        for (int i = 1; i <= 4; i++) {
            topic.publish(new Msg("e" + i, "M100001", i));
        }

        assertThat(topic.deadLetters()).extracting(d -> d.message().id()).containsExactly("e3", "e4");
        assertThat(topic.deadLetters()).allSatisfy(d -> assertThat(d.reason()).isEqualTo("subscription full"));
        release.countDown();
        assertThat(topic.awaitIdle(Duration.ofSeconds(5))).isTrue();
    }

    @Test
    void aClosedSubscriptionGetsNothingMore() throws Exception {
        Topic<Msg> topic = topic(OPTIONS);
        List<String> got = new CopyOnWriteArrayList<>();
        Topic.Subscription sub = topic.subscribe("old-report", m -> got.add(m.id()));
        topic.publish(new Msg("e1", "M100001", 1));
        assertThat(topic.awaitIdle(Duration.ofSeconds(5))).isTrue();

        sub.close();
        topic.publish(new Msg("e2", "M100001", 2));

        assertThat(topic.awaitIdle(Duration.ofSeconds(5))).isTrue();
        assertThat(got).containsExactly("e1");
        topic.subscribe("webhook", m -> { });
        assertThatThrownBy(() -> topic.subscribe("webhook", m -> { }))
                .isInstanceOf(IllegalArgumentException.class); // one name, one subscription
    }
}
