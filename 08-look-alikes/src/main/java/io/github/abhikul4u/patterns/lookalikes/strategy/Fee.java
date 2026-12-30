package io.github.abhikul4u.patterns.lookalikes.strategy;

/**
 * A computed fee, with what produced it. Months later, "why was I charged this?" is answered by the
 * plan id and version and the rule, without re-running anything.
 */
public record Fee(long paise, String planId, int planVersion, String rule) {
}
