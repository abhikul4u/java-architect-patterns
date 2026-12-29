package io.github.abhikul4u.patterns.integrating.partners.courierc;

import java.util.HashMap;
import java.util.Map;

/**
 * Stand-in for Courier C, which has two live versions of its webhook.
 *
 * <ul>
 *   <li>v1: {@code tracking_number}, {@code state}, ISO-8601 time with an offset.</li>
 *   <li>v2: adds {@code schema_version="2"}, renames {@code state} to {@code status}, splits
 *       failures into a {@code reason}, and may add fields we don't use.</li>
 * </ul>
 * Partners rarely move every customer to a new version on the same day, so both arrive at once.
 */
public final class CourierCPayloads {

    private CourierCPayloads() {
    }

    public static Map<String, String> v1(String eventId, String tracking, String state, String isoTime) {
        return Map.of("event_id", eventId, "tracking_number", tracking, "state", state, "time", isoTime);
    }

    public static Map<String, String> v2(String eventId, String tracking, String status, String reason, String isoTime) {
        Map<String, String> m = new HashMap<>();
        m.put("schema_version", "2");
        m.put("event_id", eventId);
        m.put("tracking_number", tracking);
        m.put("status", status);
        if (reason != null) {
            m.put("reason", reason);
        }
        m.put("time", isoTime);
        m.put("carbon_grams", "412");      // a new field we don't use: a tolerant reader ignores it
        return Map.copyOf(m);
    }
}
