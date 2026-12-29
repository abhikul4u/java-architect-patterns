package io.github.abhikul4u.patterns.integrating.partners.couriera;

import java.util.Map;

/**
 * Stand-in for Courier A's webhook format: flat fields, numeric status codes, time as epoch
 * milliseconds. Real payloads arrive as JSON; the stand-ins hand us already-parsed maps so the
 * examples need no JSON library.
 *
 * <pre>
 * {"id":"A-9001","awb":"AWB123","status_code":"6","ts":"1798532100000","hub":"Pune Hub"}
 * </pre>
 */
public final class CourierAPayloads {

    private CourierAPayloads() {
    }

    public static Map<String, String> sample(String id, String awb, String code, long epochMillis, String hub) {
        return Map.of("id", id, "awb", awb, "status_code", code, "ts", Long.toString(epochMillis), "hub", hub);
    }
}
