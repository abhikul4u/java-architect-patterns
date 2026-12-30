package io.github.abhikul4u.patterns.lookalikes.strategy;

/**
 * Strategy: how a merchant's fee is calculated. The caller (billing) doesn't know or care which
 * plan a merchant is on; it asks the plan. Plans are data, loaded from configuration, and every plan
 * has an id and a version, so a fee can always say which rule produced it.
 */
public sealed interface PricingPlan permits FlatRate, TieredRate {

    String id();

    int version();

    /**
     * The fee for one payment, given what the merchant has already processed this month.
     * Must be a pure function: no I/O, no clock, no state. That is what makes plans safe to cache,
     * test and replay.
     */
    Fee fee(Payment payment, long monthToDatePaise);
}
