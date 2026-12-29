package io.github.abhikul4u.patterns.sharing.multiton;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Multiton: exactly one instance per key.
 *
 * <p>Business need: the platform talks to several acquirers. Each needs its own client
 * (own endpoint, own limits, own credentials), but creating a client per payment would waste
 * connections and break the partner's limits. So: one client per acquirer, shared by everyone.
 *
 * <p>Two ways to build it, both here:
 * <ul>
 *   <li>{@link #eager()}: create all clients up front in an {@link EnumMap}. Best when the keys
 *       are few and known, because start-up fails fast if a client cannot be built.</li>
 *   <li>{@link #lazy()}: create each client on first use with {@code computeIfAbsent}. Best when
 *       some keys are rarely used. The mapping function must be quick and must not touch the
 *       same map, or it can block other callers or fail.</li>
 * </ul>
 */
public final class AcquirerClients {

    private final Map<Acquirer, AcquirerClient> clients;
    private final boolean lazy;

    private AcquirerClients(Map<Acquirer, AcquirerClient> clients, boolean lazy) {
        this.clients = clients;
        this.lazy = lazy;
    }

    /** All clients created now; the map is never modified afterwards, so it needs no locking. */
    public static AcquirerClients eager() {
        Map<Acquirer, AcquirerClient> map = new EnumMap<>(Acquirer.class);
        for (Acquirer acquirer : Acquirer.values()) {
            map.put(acquirer, new AcquirerClient(acquirer));
        }
        return new AcquirerClients(Map.copyOf(map), false);
    }

    /** Clients created on first use, once per key, even when many threads ask at the same moment. */
    public static AcquirerClients lazy() {
        return new AcquirerClients(new ConcurrentHashMap<>(), true);
    }

    /** The one client for this acquirer. Same key, same instance, every time. */
    public AcquirerClient forAcquirer(Acquirer acquirer) {
        if (lazy) {
            return clients.computeIfAbsent(acquirer, AcquirerClient::new);
        }
        return clients.get(acquirer);
    }

    /** How many clients exist right now. Never more than the number of acquirers. */
    public int size() {
        return clients.size();
    }
}
