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

    /** Node id from the environment, so two pods never generate the same prefix. 0 when unset. */
    private final int nodeId = Integer.getInteger("payments.node-id", 0) & 0x3FF;

    /** Shared state is the whole reason this is a singleton, so it must be thread-safe. */
    private final AtomicLong sequence = new AtomicLong();

    private final Clock clock = Clock.systemUTC();

    /**
     * Returns an id of the form {@code <epochMillis>-<nodeId>-<sequence>}.
     * Readable in logs and support tickets; uniqueness comes from node id plus sequence.
     */
    public String nextId() {
        return clock.millis() + "-" + nodeId + "-" + sequence.incrementAndGet();
    }
}
