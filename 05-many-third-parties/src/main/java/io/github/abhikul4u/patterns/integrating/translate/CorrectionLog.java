package io.github.abhikul4u.patterns.integrating.translate;

import java.util.ArrayList;
import java.util.List;

/**
 * Applies {@link Corrections} for one message and remembers which ones changed something.
 *
 * <p>It records the name of the rule, never the values: "trackingId: whitespace or letter case",
 * not the tracking number itself. That is enough to audit and count corrections without copying
 * partner data into the audit trail. One log per message; not shared between threads.
 */
public final class CorrectionLog {

    private final List<String> applied = new ArrayList<>();

    public String trackingId(String raw) {
        String fixed = Corrections.trackingId(raw);
        note(!fixed.equals(raw), "trackingId: whitespace or letter case");
        return fixed;
    }

    public String location(String raw) {
        String fixed = Corrections.location(raw);
        note(raw != null && !fixed.equals(raw), "location: whitespace");
        return fixed;
    }

    public long epochMillis(long value) {
        long fixed = Corrections.epochMillis(value);
        note(fixed != value, "occurredAt: epoch seconds read as milliseconds");
        return fixed;
    }

    public List<String> applied() {
        return List.copyOf(applied);
    }

    private void note(boolean changed, String rule) {
        if (changed && !applied.contains(rule)) {
            applied.add(rule);
        }
    }
}
