package io.github.abhikul4u.patterns.passing.chain;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/** Declines payments to suspended merchants. The set is read fresh on every call. */
public final class MerchantStatusCheck implements RiskCheck {

    private final Supplier<Set<String>> suspended;

    public MerchantStatusCheck(Supplier<Set<String>> suspended) {
        this.suspended = Objects.requireNonNull(suspended);
    }

    @Override public String name() { return "merchant-status"; }

    @Override
    public Optional<Decision.Stop> check(PaymentRequest payment) {
        return suspended.get().contains(payment.merchantId())
                ? Optional.of(new Decision.Decline("merchant suspended"))
                : Optional.empty();
    }
}
