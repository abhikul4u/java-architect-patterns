package io.github.abhikul4u.patterns.telling.classic;

/**
 * One dashboard widget per page view. It subscribes in its constructor, which is the usual
 * shape, so it must also unsubscribe: {@link #close()} does, and try-with-resources makes sure
 * it runs.
 */
public final class TotalsWidget implements LiveTotals.TotalsListener, AutoCloseable {

    private final LiveTotals source;
    private final String merchantId;
    private final byte[] renderBuffer = new byte[4_096]; // what a real widget holds on to
    private long shownPaise;
    private int updates;

    public TotalsWidget(LiveTotals source, String merchantId) {
        this.source = source;
        this.merchantId = merchantId;
        source.addListener(this);
    }

    @Override
    public void totalChanged(String merchantId, long totalPaise) {
        updates++;
        if (this.merchantId.equals(merchantId)) {
            shownPaise = totalPaise;
            renderBuffer[0] = (byte) totalPaise;
        }
    }

    public long shownPaise() {
        return shownPaise;
    }

    public int updates() {
        return updates;
    }

    @Override
    public void close() {
        source.removeListener(this);
    }
}
