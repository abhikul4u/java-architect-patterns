package io.github.abhikul4u.patterns.telling.checkout;

import io.github.abhikul4u.patterns.telling.events.PaymentEvent;
import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Captured;
import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Method;
import io.github.abhikul4u.patterns.telling.observer.LocalEvents;
import io.github.abhikul4u.patterns.telling.pubsub.IdempotentHandler;
import io.github.abhikul4u.patterns.telling.pubsub.Topic;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-31T06:00:00Z"), ZoneOffset.UTC);

    private Outbox outbox;
    private LocalEvents<PaymentEvent> local;
    private PaymentService payments;
    private Topic<PaymentEvent> topic;

    @BeforeEach
    void setUp() {
        outbox = new Outbox();
        local = new LocalEvents<>();
        payments = new PaymentService(CLOCK, outbox, local);
        topic = new Topic<>("payments", PaymentEvent::merchantId, new Topic.Options(4, 1_000, 3, Duration.ZERO));
    }

    @AfterEach
    void tearDown() {
        topic.close();
    }

    @Test
    void theBalanceAndTheOutboxChangeTogetherWithThePayment() {
        PaymentService.Capture c = payments.capture("pay_1", "M100001", 1_180_00, Method.UPI);

        assertThat(c.duplicate()).isFalse();
        assertThat(payments.balance("M100001")).isEqualTo(1_180_00);
        assertThat(outbox.pending()).extracting(Outbox.Entry::event).containsExactly(c.event());
        assertThat(c.event().eventId()).isEqualTo("evt_cap_pay_1");
    }

    @Test
    void aFailingLocalListenerDoesNotUndoThePayment() {
        local.subscribe("cache-evict", Captured.class, e -> {
            throw new IllegalStateException("cache down");
        });

        PaymentService.Capture c = payments.capture("pay_1", "M100001", 1_180_00, Method.UPI);

        assertThat(c.local().failures()).extracting(LocalEvents.Failure::listener).containsExactly("cache-evict");
        assertThat(payments.find("pay_1")).contains(c.event());
        assertThat(payments.balance("M100001")).isEqualTo(1_180_00);
    }

    @Test
    void capturingTheSamePaymentTwiceTellsNobodyTwice() {
        List<String> heard = new CopyOnWriteArrayList<>();
        local.subscribe("metrics", Captured.class, e -> heard.add(e.paymentId()));

        payments.capture("pay_1", "M100001", 1_180_00, Method.UPI);
        PaymentService.Capture again = payments.capture("pay_1", "M100001", 1_180_00, Method.UPI);

        assertThat(again.duplicate()).isTrue();
        assertThat(heard).containsExactly("pay_1");
        assertThat(outbox.pending()).hasSize(1);
        assertThat(payments.balance("M100001")).isEqualTo(1_180_00);
        assertThatThrownBy(() -> payments.capture("pay_1", "M100001", 2_000_00, Method.UPI))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aRelayThatCrashesAfterPublishingSendsAgainAndSubscribersHandleItOnce() throws Exception {
        List<String> webhooks = new CopyOnWriteArrayList<>();
        IdempotentHandler<PaymentEvent> webhook =
                new IdempotentHandler<>(e -> webhooks.add(e.eventId()), PaymentEvent::eventId, 10_000);
        topic.subscribe("merchant-webhook", webhook);
        payments.capture("pay_1", "M100001", 1_180_00, Method.UPI);
        payments.capture("pay_2", "M100002", 499_00, Method.CARD);

        // The relay publishes, then stops before marking anything sent.
        for (Outbox.Entry entry : outbox.pending()) {
            topic.publish(entry.event());
        }
        // On restart it finds the same entries pending and publishes them again.
        int relayed = new OutboxRelay(outbox, topic).relayOnce();

        assertThat(topic.awaitIdle(Duration.ofSeconds(5))).isTrue();
        assertThat(relayed).isEqualTo(2);
        assertThat(topic.published()).isEqualTo(4);
        assertThat(webhooks).containsExactlyInAnyOrder("evt_cap_pay_1", "evt_cap_pay_2");
        assertThat(webhook.skipped()).isEqualTo(2);
        assertThat(outbox.pending()).isEmpty();
    }

    @Test
    void theLongestPaymentIdStillMakesAValidEventId() {
        String longest = "p".repeat(64);

        PaymentService.Capture c = payments.capture(longest, "M100001", 100_00, Method.CARD);

        assertThat(c.event().eventId()).isEqualTo("evt_cap_" + longest);
        assertThat(outbox.pending()).hasSize(1);
    }

    @Test
    void eventsRefuseBadData() {
        assertThatThrownBy(() -> payments.capture("pay 1", "M100001", 100, Method.UPI))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> payments.capture("pay_1", "merchant-1", 100, Method.UPI))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> payments.capture("pay_1", "M100001", 0, Method.UPI))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PaymentEvent.Failed("e1", "p1", "M100001", "card 4111 declined", CLOCK.instant()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(payments.find("pay_1")).isEmpty();
        assertThat(outbox.pending()).isEmpty();
    }
}
