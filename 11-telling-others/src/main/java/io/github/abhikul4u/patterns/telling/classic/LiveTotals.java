package io.github.abhikul4u.patterns.telling.classic;

import java.util.ArrayList;
import java.util.List;

/**
 * The textbook Observer, kept to show its best-known production bug. The merchant dashboard
 * shows today's collections live: each widget adds itself as a listener when it is created.
 * If nobody removes it when the page closes, the subject keeps a strong reference to every
 * widget ever created, and calls all of them on every update: the lapsed-listener leak.
 *
 * <p>Not thread-safe, like most textbook versions; {@code LocalEvents} is the production one.
 */
public final class LiveTotals {

    /** The listener interface the textbook asks for. */
    public interface TotalsListener {
        void totalChanged(String merchantId, long totalPaise);
    }

    private final List<TotalsListener> listeners = new ArrayList<>();

    public void addListener(TotalsListener listener) {
        listeners.add(listener);
    }

    public void removeListener(TotalsListener listener) {
        listeners.remove(listener);
    }

    public void update(String merchantId, long totalPaise) {
        for (TotalsListener listener : listeners) {
            listener.totalChanged(merchantId, totalPaise);
        }
    }

    public int listenerCount() {
        return listeners.size();
    }
}
