package io.github.abhikul4u.patterns.lookalikes.strategy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Builds plans from configuration and keeps every version.
 *
 * <p>The plan type in configuration is matched against a closed list in a {@code switch}. It is
 * never turned into a class name: {@code Class.forName(config.get("type"))} would let whoever edits
 * the configuration choose which code runs.
 */
public final class PlanRegistry {

    private final Map<String, PricingPlan> byKey = new ConcurrentHashMap<>();

    public PricingPlan register(Map<String, String> config) {
        Objects.requireNonNull(config, "config");
        String id = required(config, "id");
        int version = Integer.parseInt(required(config, "version"));
        PricingPlan plan = switch (required(config, "type")) {
            case "flat" -> new FlatRate(id, version, Integer.parseInt(required(config, "bp")));
            case "tiered" -> new TieredRate(id, version, tiers(required(config, "tiers")));
            default -> throw new IllegalArgumentException("unknown plan type for " + id);
        };
        String key = id + "@" + version;
        if (byKey.putIfAbsent(key, plan) != null) {
            throw new IllegalArgumentException(key + " already exists; versions are never edited, only added");
        }
        return plan;
    }

    public PricingPlan get(String id, int version) {
        PricingPlan plan = byKey.get(id + "@" + version);
        if (plan == null) {
            throw new IllegalArgumentException("no plan " + id + "@" + version);
        }
        return plan;
    }

    /** "0:190,5000000000:160" means 1.90% from 0 and 1.60% from ₹5 crore month to date. */
    private static List<TieredRate.Tier> tiers(String spec) {
        List<TieredRate.Tier> tiers = new ArrayList<>();
        for (String part : spec.split(",")) {
            String[] fromAndBp = part.trim().split(":");
            if (fromAndBp.length != 2) {
                throw new IllegalArgumentException("bad tier " + part);
            }
            tiers.add(new TieredRate.Tier(Long.parseLong(fromAndBp[0]), Integer.parseInt(fromAndBp[1])));
        }
        return tiers;
    }

    private static String required(Map<String, String> config, String key) {
        String value = config.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("missing " + key);
        }
        return value.trim();
    }
}
