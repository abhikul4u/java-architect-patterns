package io.github.abhikul4u.patterns.sharing.singleton;

import java.time.Clock;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Singleton, the safest way Java offers: an enum with one constant.
 *
 * <p>Business need: every payment on this node needs a unique, roughly time-ordered id,
 * and two generators in one JVM could hand out the same sequence number.
 *
 * <p>Why an enum rather than a private constructor plus {@code getInstance()}:
 * <ul>
 *   <li>The JVM creates the constant exactly once, thread-safely, when the class is initialized.</li>
 *   <li>Reflection cannot call an enum constructor, so nobody can create a second instance.</li>
 *   <li>Serialization returns the same constant instead of a copy.</li>
 * </ul>
 *
 * <p>In a Spring application you would normally make this a bean instead (see the {@code scopes}
 * package). The enum form is for code that has no container: libraries, CLIs, agents.
 */
public enum PaymentIdGenerator {

    INSTANCE;

    /**
     * Node id from the environment, so two instances never generate the same id.
     *
     * <p>A singleton is one per JVM, not one per system: with 20 instances there are 20 generators.
     * So the node id is required and validated. Silently defaulting to 0, or masking a large value
     * into range, would make two instances hand out identical ids and nobody would notice until
     * two payments collided.
     */
    private final int nodeId = requireNodeId(System.getProperty("payments.node-id"));

    /** Shared state is the whole reason this is a singleton, so it must be thread-safe. */
    private final AtomicLong sequence = new AtomicLong();

    private final Clock clock = Clock.systemUTC();

    /**
     * Returns an id of the form {@code <epochMillis>-<nodeId>-<sequence>}.
     * Readable in logs and support tickets; uniqueness comes from node id plus sequence.
     */
    static int requireNodeId(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Set -Dpayments.node-id (0 to 1023), unique per instance");
        }
        int id = Integer.parseInt(value.trim());
        if (id < 0 || id > 1023) {
            throw new IllegalStateException("payments.node-id must be 0 to 1023, was " + id);
        }
        return id;
    }

    public String nextId() {
        return clock.millis() + "-" + nodeId + "-" + sequence.incrementAndGet();
    }
}
