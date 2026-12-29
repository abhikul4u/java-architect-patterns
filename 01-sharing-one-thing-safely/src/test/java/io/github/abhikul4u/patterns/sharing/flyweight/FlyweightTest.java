package io.github.abhikul4u.patterns.sharing.flyweight;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FlyweightTest {

    @Test
    void equalRulesAreTheSameSharedObject() {
        FeeRule a = FeeRule.of("GROCERY", "UPI", 0);
        FeeRule b = FeeRule.of("GROCERY", "UPI", 0);
        FeeRule card = FeeRule.of("GROCERY", "CARD", 180);
        assertThat(a).isSameAs(b);
        assertThat(card).isNotSameAs(a);
    }

    @Test
    void amountIsExtrinsicAndRoundingIsHalfUp() {
        FeeRule rule = FeeRule.of("ELECTRONICS", "CARD", 175); // 1.75%
        assertThat(rule.feePaise(100_000)).isEqualTo(1_750);
        assertThat(rule.feePaise(1_00)).isEqualTo(2); // 1.75 paise rounds to 2
    }

    @Test
    void millionsOfTransactionsShareAHandfulOfRules() {
        int before = FeeRule.cachedCount();
        for (int i = 0; i < 1_000_000; i++) {
            FeeRule.of(i % 2 == 0 ? "FASHION" : "TRAVEL", "CARD", 190).feePaise(i);
        }
        assertThat(FeeRule.cachedCount() - before).isLessThanOrEqualTo(2);
    }

    @Test
    @SuppressWarnings("removal")
    void theIntegerCacheMakesEqualsLookOptional() {
        Integer small1 = 127, small2 = 127;   // autoboxing calls Integer.valueOf
        Integer big1 = 128, big2 = 128;
        assertThat(small1 == small2).isTrue();  // same cached object
        assertThat(big1.equals(big2)).isTrue(); // equal values...
        // ...but == on 128 compares references, and with default JVM settings these are two objects.
        // Not asserted, because -XX:AutoBoxCacheMax can widen the cache: that is exactly why == is a bug.
        assertThat(Integer.valueOf(-128)).isSameAs(Integer.valueOf(-128));
    }

    @Test
    void sharedPatternAndPerCallMatcherGiveTheSameAnswers() {
        for (String id : new String[] {"MH-12345678", "mh-12345678", "MH-1234", null}) {
            assertThat(MerchantValidator.isValid(id)).isEqualTo(MerchantValidator.isValidSlow(id));
        }
    }
}
