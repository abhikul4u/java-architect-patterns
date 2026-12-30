package io.github.abhikul4u.patterns.lookalikes.strategy;

import io.github.abhikul4u.patterns.lookalikes.strategy.Payment.Method;
import io.github.abhikul4u.patterns.lookalikes.strategy.Payment.Network;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PricingTest {

    private static final LocalDate JAN_2020 = LocalDate.of(2020, 1, 1);
    private static final LocalDate SEP_2026 = LocalDate.of(2026, 9, 14);

    /** Illustrative configuration: dates from the regulation, as they would be loaded from config. */
    private final StatutoryRule law = new StatutoryRule(List.of(
            new StatutoryRule.Version(JAN_2020, null, null, "all UPI and RuPay debit"),
            new StatutoryRule.Version(SEP_2026, 2_000_00L, null, "UPI up to Rs 2,000 and all RuPay debit")));

    private final PricingPlan flat = new FlatRate("standard", 1, 190);
    private final PricingPlan tiered = new TieredRate("volume", 2, List.of(
            new TieredRate.Tier(0, 190), new TieredRate.Tier(1_00_00_000_00L, 160)));   // from Rs 1 crore

    private static Payment pay(LocalDate date, long paise, Method method, Network network) {
        return new Payment("P-1", date, paise, method, network);
    }

    @Test
    void theCallerAsksThePlanAndNeverChecksWhichOneItIs() {
        Payment card = pay(SEP_2026.plusDays(1), 10_000_00, Method.CREDIT_CARD, Network.VISA);   // Rs 10,000
        assertThat(law.apply(card, 0, flat)).isEqualTo(new Fee(190_00, "standard", 1, "flat 190 bp"));
        assertThat(law.apply(card, 2_00_00_000_00L, tiered).paise()).isEqualTo(160_00);
        assertThat(law.apply(card, 2_00_00_000_00L, tiered).rule()).isEqualTo("tier from 1000000000 paise at 160 bp");
    }

    @Test
    void theSlabIsChosenByVolumeBeforeThePayment() {
        Payment card = pay(SEP_2026, 1_000_00, Method.CREDIT_CARD, Network.MASTERCARD);
        assertThat(tiered.fee(card, 1_00_00_000_00L - 1).paise()).isEqualTo(19_00);
        assertThat(tiered.fee(card, 1_00_00_000_00L).paise()).isEqualTo(16_00);
    }

    @Test
    void theStatutoryRuleIsChosenByThePaymentsDate() {
        Payment bigUpiBefore = pay(SEP_2026.minusDays(1), 5_000_00, Method.UPI, Network.NONE);
        Payment bigUpiAfter = pay(SEP_2026, 5_000_00, Method.UPI, Network.NONE);
        Payment smallUpiAfter = pay(SEP_2026, 2_000_00, Method.UPI, Network.NONE);

        assertThat(law.apply(bigUpiBefore, 0, flat).paise()).isZero();
        assertThat(law.apply(bigUpiAfter, 0, flat).paise()).isEqualTo(95_00);
        assertThat(law.apply(smallUpiAfter, 0, flat))
                .isEqualTo(new Fee(0, "standard", 1, "zero by law: UPI up to Rs 2,000 and all RuPay debit"));
        assertThat(law.apply(pay(SEP_2026, 2_000_01, Method.UPI, Network.NONE), 0, flat).paise()).isEqualTo(38_00);
    }

    @Test
    void onlyUpiAndRupayDebitAreCovered() {
        LocalDate d = SEP_2026.plusMonths(1);
        assertThat(law.apply(pay(d, 1_000_00, Method.DEBIT_CARD, Network.RUPAY), 0, flat).paise()).isZero();
        assertThat(law.apply(pay(d, 50_000_00, Method.DEBIT_CARD, Network.RUPAY), 0, flat).paise()).isZero();   // no cap for RuPay debit
        assertThat(law.apply(pay(d, 1_000_00, Method.CREDIT_CARD, Network.RUPAY), 0, flat).paise()).isEqualTo(19_00);
        assertThat(law.apply(pay(d, 1_000_00, Method.DEBIT_CARD, Network.VISA), 0, flat).paise()).isEqualTo(19_00);
        assertThat(law.apply(pay(d, 1_000_00, Method.NET_BANKING, Network.NONE), 0, flat).paise()).isEqualTo(19_00);
    }

    @Test
    void beforeTheFirstVersionThereWasNoSuchRule() {
        Payment oldUpi = pay(LocalDate.of(2019, 6, 1), 1_000_00, Method.UPI, Network.NONE);
        assertThat(law.apply(oldUpi, 0, flat).paise()).isEqualTo(19_00);
    }

    @Test
    void badRuleVersionsAreRefused() {
        assertThatThrownBy(() -> new StatutoryRule(List.of(
                new StatutoryRule.Version(SEP_2026, null, null, "a"), new StatutoryRule.Version(SEP_2026, 1L, null, "b"))))
                .hasMessageContaining("two versions start on 2026-09-14");
        assertThatThrownBy(() -> new StatutoryRule.Version(SEP_2026, -1L, null, "a")).hasMessageContaining("can't be negative");
        assertThatThrownBy(() -> new StatutoryRule(List.of())).hasMessageContaining("at least one version");
    }

    @Test
    void roundingIsHalfUpAndOverflowIsAnError() {
        // 1.90% of 25 paise = 0.475 paise: rounds to 0; of 27 paise = 0.513: rounds to 1.
        assertThat(flat.fee(pay(SEP_2026, 25, Method.NET_BANKING, Network.NONE), 0).paise()).isZero();
        assertThat(flat.fee(pay(SEP_2026, 27, Method.NET_BANKING, Network.NONE), 0).paise()).isEqualTo(1);
        assertThatThrownBy(() -> flat.fee(pay(SEP_2026, Long.MAX_VALUE / 100, Method.NET_BANKING, Network.NONE), 0))
                .isInstanceOf(ArithmeticException.class);
    }

    @Test
    void badPlansAreRefusedWhenLoaded() {
        assertThatThrownBy(() -> new FlatRate("x", 1, 5_000)).hasMessageContaining("basis points must be 0 to 1000");
        assertThatThrownBy(() -> new TieredRate("x", 1, List.of(new TieredRate.Tier(100, 190))))
                .hasMessageContaining("first tier must start at 0");
        assertThatThrownBy(() -> new TieredRate("x", 1, List.of(new TieredRate.Tier(0, 190), new TieredRate.Tier(0, 150))))
                .hasMessageContaining("strictly increasing");
        assertThatThrownBy(() -> new FlatRate("x", 0, 100)).hasMessageContaining("version must be 1 or more");
    }

    @Test
    void paymentsMustBeConsistent() {
        assertThatThrownBy(() -> pay(SEP_2026, 100, Method.UPI, Network.RUPAY)).hasMessageContaining("must not have one");
        assertThatThrownBy(() -> pay(SEP_2026, 100, Method.CREDIT_CARD, Network.NONE)).hasMessageContaining("cards need a network");
        assertThatThrownBy(() -> pay(SEP_2026, 0, Method.UPI, Network.NONE)).hasMessageContaining("amount must be positive");
    }

    @Test
    void theRegistryBuildsOnlyKnownTypesAndNeverEditsAVersion() {
        PlanRegistry registry = new PlanRegistry();
        registry.register(Map.of("id", "standard", "version", "1", "type", "flat", "bp", "190"));
        registry.register(Map.of("id", "standard", "version", "2", "type", "flat", "bp", "175"));
        registry.register(Map.of("id", "volume", "version", "1", "type", "tiered", "tiers", "0:190, 10000000000:160"));

        assertThat(registry.get("standard", 1)).isEqualTo(new FlatRate("standard", 1, 190));
        assertThat(registry.get("standard", 2)).isEqualTo(new FlatRate("standard", 2, 175));
        assertThat(registry.get("volume", 1)).isInstanceOf(TieredRate.class);
        assertThatThrownBy(() -> registry.register(Map.of("id", "standard", "version", "1", "type", "flat", "bp", "100")))
                .hasMessageContaining("versions are never edited");
        assertThatThrownBy(() -> registry.register(Map.of("id", "evil", "version", "1", "type", "java.lang.Runtime")))
                .hasMessageContaining("unknown plan type");
        assertThatThrownBy(() -> registry.register(Map.of("id", "x", "version", "1", "type", "flat")))
                .hasMessageContaining("missing bp");
    }
}
