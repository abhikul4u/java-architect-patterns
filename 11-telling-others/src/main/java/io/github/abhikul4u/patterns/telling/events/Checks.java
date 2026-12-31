package io.github.abhikul4u.patterns.telling.events;

import java.time.Instant;
import java.util.Objects;
import java.util.regex.Pattern;

/** Validation shared by the event records. An event that can't be built can't be published. */
final class Checks {

    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Pattern EVENT_ID = Pattern.compile("[A-Za-z0-9_-]{1,80}"); // room for a prefix on a 64-character id
    private static final Pattern MERCHANT = Pattern.compile("M\\d{6}");
    private static final Pattern REASON = Pattern.compile("[A-Z][A-Z0-9_]{1,31}");

    private Checks() {
    }

    static void ids(String eventId, String paymentId, String merchantId, Instant at) {
        if (eventId == null || !EVENT_ID.matcher(eventId).matches()) {
            throw new IllegalArgumentException("eventId must be 1 to 80 letters, digits, _ or -");
        }
        id("paymentId", paymentId);
        if (merchantId == null || !MERCHANT.matcher(merchantId).matches()) {
            throw new IllegalArgumentException("merchantId must look like M123456");
        }
        Objects.requireNonNull(at, "at");
    }

    static void id(String name, String value) {
        if (value == null || !ID.matcher(value).matches()) {
            throw new IllegalArgumentException(name + " must be 1 to 64 letters, digits, _ or -");
        }
    }

    static void positive(long amountPaise) {
        if (amountPaise <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }

    static void reasonCode(String code) {
        if (code == null || !REASON.matcher(code).matches()) {
            throw new IllegalArgumentException("reasonCode must be a short upper-case code, such as BANK_DECLINED");
        }
    }
}
