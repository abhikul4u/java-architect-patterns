package io.github.abhikul4u.patterns.passing.chain;

import io.github.abhikul4u.patterns.passing.chain.classic.LinkedCheck;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RiskChainTest {

    private final Set<String> suspended = ConcurrentHashMap.newKeySet();
    private final AtomicReference<Set<String>> blocked = new AtomicReference<>(Set.of());
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-30T09:00:00Z"));

    private RiskChain chain() {
        return RiskChain.of("risk-2026-12", List.of(
                new MerchantStatusCheck(() -> suspended),
                new AmountLimitCheck(Map.of("JEWELLERY", 2_00_000_00L), 50_000_00L),
                new BlocklistCheck(blocked::get),
                new VelocityCheck(5, Duration.ofSeconds(60), clock)));
    }

    private static PaymentRequest pay(String payer, String category, long paise) {
        return new PaymentRequest("P-" + payer + paise, "M100001", payer, category, paise);
    }

    @Test
    void theOrderIsDataYouCanTest() {
        // Cheap, stateless checks first; the check that writes state runs last.
        assertThat(chain().order()).containsExactly("merchant-status", "amount-limit", "blocklist", "velocity");
    }

    @Test
    void aCleanPaymentPassesEveryCheckAndTheTrailSaysSo() {
        ChainResult result = chain().decide(pay("U1", "GROCERY", 1_250_00));

        assertThat(result.decision()).isEqualTo(new Decision.Allow());
        assertThat(result.decidedBy()).isEqualTo(ChainResult.ALL_PASSED);
        assertThat(result.chainVersion()).isEqualTo("risk-2026-12");
        assertThat(result.trail()).extracting(Step::outcome).containsOnly(Step.Outcome.PASSED).hasSize(4);
    }

    @Test
    void theFirstCheckToStopDecidesAndTheRestDoNotRun() {
        blocked.set(Set.of("U9"));
        ChainResult result = chain().decide(pay("U9", "GROCERY", 60_000_00));

        // Over the default limit and blocked: the amount check comes first, so it decides.
        assertThat(result.decision()).isEqualTo(new Decision.Decline("amount over category limit"));
        assertThat(result.decidedBy()).isEqualTo("amount-limit");
        assertThat(result.trail()).extracting(Step::check).containsExactly("merchant-status", "amount-limit");
    }

    @Test
    void categoryLimitsDifferAndUnknownCategoriesGetTheDefault() {
        assertThat(chain().decide(pay("U1", "JEWELLERY", 1_50_000_00)).decision()).isEqualTo(new Decision.Allow());
        assertThat(chain().decide(pay("U2", "SOMETHING_NEW", 50_000_01)).decidedBy()).isEqualTo("amount-limit");
        assertThat(chain().decide(pay("U3", "SOMETHING_NEW", 50_000_00)).decision()).isEqualTo(new Decision.Allow());
    }

    @Test
    void blocklistUpdatesNeedNoRestart() {
        RiskChain chain = chain();
        assertThat(chain.decide(pay("U7", "GROCERY", 100_00)).decision()).isEqualTo(new Decision.Allow());
        blocked.set(Set.of("U7"));
        assertThat(chain.decide(pay("U7", "GROCERY", 100_00)).decidedBy()).isEqualTo("blocklist");
    }

    @Test
    void theSixthAttemptInAMinuteGoesToReviewAndTheWindowSlides() {
        RiskChain chain = chain();
        for (int i = 1; i <= 5; i++) {
            assertThat(chain.decide(pay("U5", "GROCERY", i * 100L)).decision()).isEqualTo(new Decision.Allow());
            clock.advance(Duration.ofSeconds(5));
        }
        ChainResult sixth = chain.decide(pay("U5", "GROCERY", 600));
        assertThat(sixth.decision()).isInstanceOf(Decision.Review.class);
        assertThat(sixth.decidedBy()).isEqualTo("velocity");

        clock.advance(Duration.ofSeconds(61));
        assertThat(chain.decide(pay("U5", "GROCERY", 700)).decision()).isEqualTo(new Decision.Allow());
    }

    @Test
    void aBrokenCheckSendsThePaymentToReviewNeverToAllow() {
        RiskCheck broken = new RiskCheck() {
            @Override public String name() { return "device-score"; }
            @Override public Optional<Decision.Stop> check(PaymentRequest p) { throw new IllegalStateException("score service timed out"); }
        };
        RiskCheck returnsNull = new RiskCheck() {
            @Override public String name() { return "returns-null"; }
            @Override public Optional<Decision.Stop> check(PaymentRequest p) { return null; }
        };

        ChainResult a = RiskChain.of("v1", List.of(broken)).decide(pay("U1", "GROCERY", 100));
        ChainResult b = RiskChain.of("v1", List.of(returnsNull)).decide(pay("U1", "GROCERY", 100));

        assertThat(a.decision()).isEqualTo(new Decision.Review("check failed: device-score"));
        assertThat(a.trail()).containsExactly(new Step("device-score", Step.Outcome.ERROR, "IllegalStateException"));
        assertThat(b.decision()).isEqualTo(new Decision.Review("check failed: returns-null"));
    }

    @Test
    void aChainRefusesDuplicateOrMissingChecks() {
        BlocklistCheck one = new BlocklistCheck(Set::of);
        assertThatThrownBy(() -> RiskChain.of("v1", List.of(one, new BlocklistCheck(Set::of))))
                .hasMessageContaining("duplicate check: blocklist");
        assertThatThrownBy(() -> RiskChain.of("v1", List.of())).hasMessageContaining("at least one");
        assertThatThrownBy(() -> RiskChain.of(" ", List.of(one))).hasMessageContaining("version");
    }

    @Test
    void theTrailCannotBeChangedAfterTheDecision() {
        ChainResult result = chain().decide(pay("U1", "GROCERY", 100));
        assertThatThrownBy(() -> result.trail().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void theClassicLinkedChainAndTheListChainAgree() {
        Random random = new Random(9);
        for (int i = 0; i < 2_000; i++) {
            Set<String> suspendedNow = random.nextInt(10) == 0 ? Set.of("M100001") : Set.of();
            Set<String> blockedNow = random.nextInt(10) == 0 ? Set.of("U" + i) : Set.of();
            List<RiskCheck> checks = List.of(
                    new MerchantStatusCheck(() -> suspendedNow),
                    new AmountLimitCheck(Map.of("JEWELLERY", 2_00_000_00L), 50_000_00L),
                    new BlocklistCheck(() -> blockedNow));
            LinkedCheck head = LinkedCheck.of(checks.get(0));
            head.then(LinkedCheck.of(checks.get(1))).then(LinkedCheck.of(checks.get(2)));

            String category = random.nextBoolean() ? "JEWELLERY" : "GROCERY";
            PaymentRequest p = pay("U" + i, category, 1 + random.nextInt(3_00_000_00));
            assertThat(head.handle(p)).isEqualTo(RiskChain.of("v1", checks).decide(p).decision());
        }
    }

    @Test
    void velocityCountsEveryConcurrentAttempt() throws Exception {
        VelocityCheck velocity = new VelocityCheck(100, Duration.ofMinutes(1), clock);
        AtomicInteger reviews = new AtomicInteger();
        Thread[] threads = new Thread[8];
        for (int t = 0; t < threads.length; t++) {
            threads[t] = Thread.ofVirtual().start(() -> {
                for (int i = 0; i < 25; i++) {
                    if (velocity.check(pay("U1", "GROCERY", 100)).isPresent()) reviews.incrementAndGet();
                }
            });
        }
        for (Thread thread : threads) thread.join();
        // 200 attempts against a limit of 100: exactly 100 go to review, no lost updates.
        assertThat(reviews.get()).isEqualTo(100);
    }

    @Test
    void velocityMemoryStaysBoundedUnderAFloodAndIdlePayersAreEvicted() {
        VelocityCheck velocity = new VelocityCheck(5, Duration.ofSeconds(60), clock);
        for (int i = 0; i < 100_000; i++) velocity.check(pay("FLOOD", "GROCERY", 100));
        for (int i = 0; i < 1_000; i++) velocity.check(pay("U" + i, "GROCERY", 100));
        // The flood still goes to review, and no payer holds more than six timestamps (not visible
        // here, but 100,000 attempts would otherwise be 100,000 entries for one payer).
        assertThat(velocity.check(pay("FLOOD", "GROCERY", 100))).isPresent();
        assertThat(velocity.trackedPayers()).isEqualTo(1_001);

        clock.advance(Duration.ofSeconds(61));
        velocity.evictIdle();
        assertThat(velocity.trackedPayers()).isZero();
        assertThat(velocity.check(pay("FLOOD", "GROCERY", 100))).isEmpty();
    }

    /** A clock a test can move forward. */
    static final class MutableClock extends Clock {
        private Instant now;
        MutableClock(Instant start) { this.now = start; }
        void advance(Duration d) { now = now.plus(d); }
        @Override public Instant instant() { return now; }
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
    }
}
