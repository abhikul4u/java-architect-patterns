package io.github.abhikul4u.patterns.creating.factory;

import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Factory: one place that decides which processor to create for a payment method.
 *
 * <p>Two styles are shown, because both are common and each has a cost:
 * <ul>
 *   <li>{@link #forMethod}: an exhaustive {@code switch} over an enum. The compiler checks that every
 *       method is handled. Best when the set of types is closed and owned by one team.</li>
 *   <li>{@link Registry}: a map from key to {@link Supplier}. New types can be registered without
 *       touching the factory. Best for plugins, but a missing entry is only found at run time,
 *       so the registry checks completeness at startup.</li>
 * </ul>
 */
public final class PaymentProcessors {

    private PaymentProcessors() { }

    /** Static factory method. Callers ask for a method and get the right processor. */
    public static PaymentProcessor forMethod(PaymentMethod method) {
        Objects.requireNonNull(method, "method");
        // No default branch on purpose: adding a new enum constant makes this switch fail to compile.
        return switch (method) {
            case UPI -> new PaymentProcessor.Upi();
            case CARD -> new PaymentProcessor.Card(180);
            case NET_BANKING -> new PaymentProcessor.NetBanking(1_000);
            case WALLET -> new PaymentProcessor.Wallet(150, 5_000);
        };
    }

    /** Uses the processor: pattern matching over the sealed type, also checked by the compiler. */
    public static String describe(PaymentProcessor processor) {
        return switch (processor) {
            case PaymentProcessor.Upi u -> "UPI, no merchant fee";
            case PaymentProcessor.Card c -> "Card, " + c.rateBasisPoints() + " basis points";
            case PaymentProcessor.NetBanking n -> "Net banking, flat " + n.flatFeePaise() + " paise";
            case PaymentProcessor.Wallet w -> "Wallet, " + w.rateBasisPoints() + " basis points, cap " + w.capPaise();
        };
    }

    /**
     * Registry-style factory for open sets, for example processors contributed by other modules.
     * Immutable once built, and it refuses to start with a gap.
     */
    public static final class Registry {

        private final Map<PaymentMethod, Supplier<PaymentProcessor>> suppliers;

        public Registry(Map<PaymentMethod, Supplier<PaymentProcessor>> suppliers) {
            this.suppliers = Map.copyOf(suppliers);
            for (PaymentMethod method : PaymentMethod.values()) {
                if (!this.suppliers.containsKey(method)) {
                    // Fail at startup, not on the first wallet payment of a festival sale.
                    throw new IllegalStateException("No processor registered for " + method);
                }
            }
        }

        public PaymentProcessor create(PaymentMethod method) {
            return suppliers.get(Objects.requireNonNull(method, "method")).get();
        }
    }
}
