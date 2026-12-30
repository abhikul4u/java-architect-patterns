package io.github.abhikul4u.patterns.passing.chain;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/** Declines payers on the blocklist. The supplier returns the current snapshot, so updates need no restart. */
public final class BlocklistCheck implements RiskCheck {

    private final Supplier<Set<String>> blocked;

    public BlocklistCheck(Supplier<Set<String>> blocked) {
        this.blocked = Objects.requireNonNull(blocked);
    }

    @Override public String name() { return "blocklist"; }

    @Override
    public Optional<Decision.Stop> check(PaymentRequest payment) {
        return blocked.get().contains(payment.payerId())
                ? Optional.of(new Decision.Decline("payer blocked"))
                : Optional.empty();
    }
}
