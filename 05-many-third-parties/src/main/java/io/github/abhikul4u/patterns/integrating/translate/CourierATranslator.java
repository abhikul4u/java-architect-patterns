package io.github.abhikul4u.patterns.integrating.translate;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;
import io.github.abhikul4u.patterns.integrating.canonical.ShipmentStatus;

import java.time.Instant;
import java.util.Map;

import static io.github.abhikul4u.patterns.integrating.translate.MessageTranslator.required;

/** Courier A: numeric status codes and epoch milliseconds. */
public final class CourierATranslator implements MessageTranslator {

    private static final String PARTNER = "courier-a";

    @Override
    public String partner() {
        return PARTNER;
    }

    @Override
    public String mappingVersion() {
        return "courier-a@2026-12-29";
    }

    @Override
    public ShipmentEvent translate(Map<String, String> m, CorrectionLog fixes) {
        String code = required(m, "status_code", PARTNER);
        Instant at;
        try {
            at = Instant.ofEpochMilli(fixes.epochMillis(Long.parseLong(required(m, "ts", PARTNER))));
        } catch (NumberFormatException e) {
            throw new TranslationException(PARTNER + ": ts is not epoch milliseconds", e);
        }
        return new ShipmentEvent(
                required(m, "id", PARTNER),
                PARTNER,
                fixes.trackingId(required(m, "awb", PARTNER)),
                statusFor(code),
                at,
                fixes.location(m.get("hub")),   // optional: a missing hub is not an error
                code);
    }

    /** Courier A's codes, from their API document, mapped once, here. */
    static ShipmentStatus statusFor(String code) {
        return switch (code) {
            case "1" -> ShipmentStatus.BOOKED;
            case "2" -> ShipmentStatus.PICKED_UP;
            case "3", "4", "5" -> ShipmentStatus.IN_TRANSIT;    // three hub-level codes we don't need apart
            case "6" -> ShipmentStatus.OUT_FOR_DELIVERY;
            case "7" -> ShipmentStatus.DELIVERED;
            case "8" -> ShipmentStatus.DELIVERY_FAILED;
            case "9" -> ShipmentStatus.RETURN_TO_ORIGIN;
            case "10" -> ShipmentStatus.RETURNED;
            default -> ShipmentStatus.UNKNOWN;                    // keep the event; alert on it
        };
    }
}
