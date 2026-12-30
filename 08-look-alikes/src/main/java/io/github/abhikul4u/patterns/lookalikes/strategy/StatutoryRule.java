package io.github.abhikul4u.patterns.lookalikes.strategy;

import io.github.abhikul4u.patterns.lookalikes.strategy.Payment.Method;
import io.github.abhikul4u.patterns.lookalikes.strategy.Payment.Network;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * A rule set by law, not by a commercial plan: no fee may be charged on certain payments.
 *
 * <p>In India, UPI and RuPay debit card payments carried no merchant fee from January 2020. A 2026
 * amendment allowed fees again, and a notification kept them at zero for such payments up to
 * ₹2,000. The rule is a list of dated versions, chosen by the payment's date, so a fee recomputed
 * for an old payment uses the rule that applied then. The dates and limits below are configuration
 * for this example; take the real ones from the regulation and your bank.
 *
 * <p>The rule wraps every plan (a Decorator, post 6) so no plan can forget it.
 */
public final class StatutoryRule {

    /** From {@code effectiveFrom}, UPI and RuPay debit payments up to {@code zeroUpToPaise} are free; null means all of them. */
    public record Version(LocalDate effectiveFrom, Long zeroUpToPaise, String citation) {
        public Version {
            Objects.requireNonNull(effectiveFrom, "effectiveFrom");
            Objects.requireNonNull(citation, "citation");
        }
    }

    private final List<Version> versions;

    public StatutoryRule(List<Version> versions) {
        this.versions = versions.stream().sorted(Comparator.comparing(Version::effectiveFrom)).toList();
        if (this.versions.isEmpty()) {
            throw new IllegalArgumentException("at least one version is needed");
        }
    }

    public Fee apply(Payment payment, long monthToDatePaise, PricingPlan plan) {
        Version rule = versionFor(payment.date());
        if (rule != null && covered(payment)
                && (rule.zeroUpToPaise() == null || payment.amountPaise() <= rule.zeroUpToPaise())) {
            return new Fee(0, plan.id(), plan.version(), "zero by law: " + rule.citation());
        }
        return plan.fee(payment, monthToDatePaise);
    }

    private Version versionFor(LocalDate date) {
        Version found = null;
        for (Version v : versions) {
            if (!v.effectiveFrom().isAfter(date)) {
                found = v;
            }
        }
        return found;      // null before the first version: the rule didn't exist yet
    }

    private static boolean covered(Payment p) {
        return p.method() == Method.UPI || (p.method() == Method.DEBIT_CARD && p.network() == Network.RUPAY);
    }
}
