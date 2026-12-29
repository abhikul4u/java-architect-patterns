package io.github.abhikul4u.patterns.sharing.flyweight;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Flyweight: share the part that is the same, pass in the part that differs.
 *
 * <p>Business need: a festival sale settles millions of transactions in a batch. Each one needs a
 * fee rule, but there are only a few dozen distinct rules (merchant category x payment method).
 * Creating a rule object per transaction would allocate millions of identical objects.
 *
 * <ul>
 *   <li><b>Intrinsic state</b> (shared, immutable): category, method, rate in basis points.</li>
 *   <li><b>Extrinsic state</b> (per call, never stored): the transaction amount.</li>
 * </ul>
 *
 * <p>The record is immutable, which is what makes sharing it safe. A mutable flyweight is a bug:
 * one caller's change would leak into every other transaction.
 */
public record FeeRule(String merchantCategory, String paymentMethod, int rateBasisPoints) {

    private static final ConcurrentMap<FeeRule, FeeRule> CACHE = new ConcurrentHashMap<>();

    public FeeRule {
        Objects.requireNonNull(merchantCategory);
        Objects.requireNonNull(paymentMethod);
        if (rateBasisPoints < 0 || rateBasisPoints > 10_000) {
            throw new IllegalArgumentException("rate must be 0 to 10000 basis points");
        }
    }

    /**
     * The shared instance for these values. Equal inputs return the identical object.
     * The cache is safe to keep unbounded only because the set of rules is small and fixed;
     * an unbounded flyweight cache over user input is a memory leak.
     */
    public static FeeRule of(String merchantCategory, String paymentMethod, int rateBasisPoints) {
        FeeRule candidate = new FeeRule(merchantCategory, paymentMethod, rateBasisPoints);
        return CACHE.computeIfAbsent(candidate, k -> k);
    }

    /**
     * Fee for one transaction. The amount is extrinsic: supplied by the caller, never stored here.
     * Integer paise, rounded half-up, so no floating-point money (see post 3).
     */
    public long feePaise(long amountPaise) {
        return Math.floorDiv(amountPaise * rateBasisPoints + 5_000, 10_000);
    }

    /** Number of distinct shared rules, for tests and metrics. */
    static int cachedCount() {
        return CACHE.size();
    }
}
