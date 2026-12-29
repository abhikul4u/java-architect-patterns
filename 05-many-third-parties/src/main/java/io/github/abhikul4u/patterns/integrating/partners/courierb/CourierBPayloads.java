package io.github.abhikul4u.patterns.integrating.partners.courierb;

import java.util.Map;

/**
 * Stand-in for Courier B's format: short scan codes and a local date-time with no time zone.
 * Their API document says the time is Indian Standard Time; the payload itself does not.
 *
 * <pre>
 * {"scan_id":"B-77","waybill":"WB555","scan_type":"OFD","scan_time":"29-12-2026 09:05:00","city":"Nagpur"}
 * </pre>
 */
public final class CourierBPayloads {

    private CourierBPayloads() {
    }

    public static Map<String, String> sample(String scanId, String waybill, String scanType, String scanTime, String city) {
        return Map.of("scan_id", scanId, "waybill", waybill, "scan_type", scanType, "scan_time", scanTime, "city", city);
    }
}
