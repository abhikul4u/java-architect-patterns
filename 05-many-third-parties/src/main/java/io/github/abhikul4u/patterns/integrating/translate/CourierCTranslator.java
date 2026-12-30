package io.github.abhikul4u.patterns.integrating.translate;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;
import io.github.abhikul4u.patterns.integrating.canonical.ShipmentStatus;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Map;

import static io.github.abhikul4u.patterns.integrating.translate.MessageTranslator.required;

/**
 * Courier C, versions 1 and 2, in one Tolerant Reader.
 *
 * <p>We read only the fields we need and ignore the rest, so Courier C can add fields without
 * breaking us. The version decides which field holds the status. A version we have never seen is
 * rejected loudly: guessing at a new format is how wrong data gets in quietly.
 */
public final class CourierCTranslator implements MessageTranslator {

    private static final String PARTNER = "courier-c";

    @Override
    public String partner() {
        return PARTNER;
    }

    @Override
    public String mappingVersion() {
        return "courier-c@2026-12-29 (v1, v2)";
    }

    @Override
    public ShipmentEvent translate(Map<String, String> m, CorrectionLog fixes) {
        String version = m.getOrDefault("schema_version", "1");   // v1 had no version field at all
        String partnerStatus;
        ShipmentStatus status;
        switch (version) {
            case "1" -> {
                partnerStatus = required(m, "state", PARTNER);
                status = fromV1(partnerStatus.toLowerCase(Locale.ROOT));
            }
            case "2" -> {
                String s = required(m, "status", PARTNER);
                String reason = m.get("reason");
                partnerStatus = reason == null ? s : s + ":" + reason;
                status = fromV2(s.toUpperCase(Locale.ROOT));
            }
            default -> throw new TranslationException(PARTNER + ": unsupported schema_version " + version);
        }
        Instant at;
        try {
            at = OffsetDateTime.parse(required(m, "time", PARTNER)).toInstant();   // carries its own offset
        } catch (DateTimeParseException e) {
            throw new TranslationException(PARTNER + ": time is not ISO-8601 with an offset", e);
        }
        return new ShipmentEvent(required(m, "event_id", PARTNER), PARTNER,
                fixes.trackingId(required(m, "tracking_number", PARTNER)), status, at,
                fixes.location(m.get("location")), partnerStatus);
    }

    static ShipmentStatus fromV1(String state) {
        return switch (state) {
            case "created" -> ShipmentStatus.BOOKED;
            case "picked" -> ShipmentStatus.PICKED_UP;
            case "moving" -> ShipmentStatus.IN_TRANSIT;
            case "out_for_delivery" -> ShipmentStatus.OUT_FOR_DELIVERY;
            case "delivered" -> ShipmentStatus.DELIVERED;
            case "failed" -> ShipmentStatus.DELIVERY_FAILED;
            case "returning" -> ShipmentStatus.RETURN_TO_ORIGIN;
            case "returned" -> ShipmentStatus.RETURNED;
            default -> ShipmentStatus.UNKNOWN;
        };
    }

    static ShipmentStatus fromV2(String status) {
        return switch (status) {
            case "CREATED" -> ShipmentStatus.BOOKED;
            case "PICKED_UP" -> ShipmentStatus.PICKED_UP;
            case "IN_TRANSIT" -> ShipmentStatus.IN_TRANSIT;
            case "OUT_FOR_DELIVERY" -> ShipmentStatus.OUT_FOR_DELIVERY;
            case "DELIVERED" -> ShipmentStatus.DELIVERED;
            case "ATTEMPT_FAILED" -> ShipmentStatus.DELIVERY_FAILED;
            case "RTO_INITIATED" -> ShipmentStatus.RETURN_TO_ORIGIN;
            case "RTO_DELIVERED" -> ShipmentStatus.RETURNED;
            default -> ShipmentStatus.UNKNOWN;
        };
    }
}
