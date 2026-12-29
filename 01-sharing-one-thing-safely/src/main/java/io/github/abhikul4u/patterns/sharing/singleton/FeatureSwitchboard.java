package io.github.abhikul4u.patterns.sharing.singleton;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Double-checked locking, shown because people still write it, and usually get it wrong.
 *
 * <p>Prefer the enum ({@link PaymentIdGenerator}) or the holder idiom ({@link CurrencyCatalog}).
 * Use this form only when the instance needs runtime input that a static holder cannot see,
 * and you cannot use a container.
 *
 * <p>The one line people miss is {@code volatile}. Without it, the Java Memory Model allows
 * another thread to see a non-null reference to an object whose constructor has not finished,
 * because writes can be reordered. With {@code volatile}, the write of the reference
 * happens-after the constructor, so a reader that sees the reference sees a complete object.
 */
public final class FeatureSwitchboard {

    /** volatile is not optional here. Remove it and the class is broken, though tests may pass. */
    private static volatile FeatureSwitchboard instance;

    private final Map<String, Boolean> switches = new ConcurrentHashMap<>();
    private final String environment;

    private FeatureSwitchboard(String environment) {
        this.environment = environment;
    }

    /**
     * Returns the one switchboard, creating it on first call with the given environment.
     * Later calls ignore the argument: the first caller wins, which callers must know.
     */
    public static FeatureSwitchboard instance(String environment) {
        FeatureSwitchboard local = instance;          // one volatile read on the fast path
        if (local == null) {
            synchronized (FeatureSwitchboard.class) {
                local = instance;                     // check again: another thread may have won
                if (local == null) {
                    local = new FeatureSwitchboard(environment);
                    instance = local;                 // safe publication through the volatile write
                }
            }
        }
        return local;
    }

    public String environment() {
        return environment;
    }

    public void set(String feature, boolean on) {
        switches.put(feature, on);
    }

    public boolean isOn(String feature) {
        return switches.getOrDefault(feature, false);
    }
}
