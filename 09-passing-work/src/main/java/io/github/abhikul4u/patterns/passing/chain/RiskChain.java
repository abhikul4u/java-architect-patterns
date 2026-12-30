package io.github.abhikul4u.patterns.passing.chain;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Chain of Responsibility as an immutable, ordered list of checks. The order is data you
 * can print and test, the chain is versioned, every step is recorded, and a check that
 * fails sends the payment to review: a broken check never lets money through.
 */
public final class RiskChain {

    private final String version;
    private final List<RiskCheck> checks;

    private RiskChain(String version, List<RiskCheck> checks) {
        this.version = version;
        this.checks = checks;
    }

    public static RiskChain of(String version, List<? extends RiskCheck> checks) {
        if (version == null || version.isBlank()) throw new IllegalArgumentException("version is required");
        if (checks == null || checks.isEmpty()) throw new IllegalArgumentException("a chain needs at least one check");
        Set<String> names = new HashSet<>();
        for (RiskCheck check : checks) {
            Objects.requireNonNull(check, "check");
            if (check.name() == null || check.name().isBlank()) throw new IllegalArgumentException("every check needs a name");
            if (!names.add(check.name())) throw new IllegalArgumentException("duplicate check: " + check.name());
        }
        return new RiskChain(version, List.copyOf(checks));
    }

    public ChainResult decide(PaymentRequest payment) {
        Objects.requireNonNull(payment, "payment");
        List<Step> trail = new ArrayList<>(checks.size());
        for (RiskCheck check : checks) {
            Optional<Decision.Stop> stop;
            try {
                stop = Objects.requireNonNull(check.check(payment), "check returned null");
            } catch (RuntimeException e) {
                // Fail closed: an exception (a timed-out call included) or a null is not a pass.
                trail.add(new Step(check.name(), Step.Outcome.ERROR, e.getClass().getSimpleName()));
                return new ChainResult(payment.paymentId(), new Decision.Review("check failed: " + check.name()),
                        check.name(), version, trail);
            }
            if (stop.isPresent()) {
                trail.add(new Step(check.name(), Step.Outcome.STOPPED, stop.get().reason()));
                return new ChainResult(payment.paymentId(), stop.get(), check.name(), version, trail);
            }
            trail.add(new Step(check.name(), Step.Outcome.PASSED, ""));
        }
        return new ChainResult(payment.paymentId(), new Decision.Allow(), ChainResult.ALL_PASSED, version, trail);
    }

    /** The order the checks run in, for tests, logs and reviews. */
    public List<String> order() {
        return checks.stream().map(RiskCheck::name).toList();
    }

    public String version() {
        return version;
    }
}
