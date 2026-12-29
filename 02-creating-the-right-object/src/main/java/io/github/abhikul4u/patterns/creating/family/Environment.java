package io.github.abhikul4u.patterns.creating.family;

import java.util.Locale;

/**
 * The partner environment, parsed once from configuration.
 *
 * <p>A typed value instead of a raw string: "Live", "prod" or "live " never reach the factory.
 * Every id created in an environment carries its prefix, so a sandbox id can be recognized
 * anywhere it travels, the same idea as payment providers that prefix test and live API keys.
 */
public enum Environment {
    SANDBOX("sbx_"),
    LIVE("live_");

    private final String idPrefix;

    Environment(String idPrefix) {
        this.idPrefix = idPrefix;
    }

    public String idPrefix() {
        return idPrefix;
    }

    /** Strict parsing: exact, known values only. A typo stops startup instead of picking a default. */
    public static Environment parse(String value) {
        if (value == null) {
            throw new IllegalArgumentException("partner environment is not configured");
        }
        return switch (value) {
            case "sandbox" -> SANDBOX;
            case "live" -> LIVE;
            default -> throw new IllegalArgumentException(
                    "Unknown partner environment '" + value + "'; expected sandbox or live");
        };
    }

    /** Defense in depth: refuses to act on an id that belongs to the other environment. */
    public void requireOwnId(String id) {
        if (id == null || !id.startsWith(idPrefix)) {
            throw new IllegalArgumentException(
                    name().toLowerCase(Locale.ROOT) + " service refused id '" + id + "' from another environment");
        }
    }
}
