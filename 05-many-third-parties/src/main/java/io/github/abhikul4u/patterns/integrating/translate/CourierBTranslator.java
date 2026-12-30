package io.github.abhikul4u.patterns.integrating.translate;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;
import io.github.abhikul4u.patterns.integrating.canonical.ShipmentStatus;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Map;

import static io.github.abhikul4u.patterns.integrating.translate.MessageTranslator.required;

/**
 * Courier B: short scan codes and a local time with no zone.
 *
 * <p>The time zone is the trap. "29-12-2026 09:05:00" means nothing until we say which zone. Their
 * contract says IST, so we attach {@code Asia/Kolkata} here, once, and store an {@link Instant}.
 * Store the local text as-is and a dashboard in another region shows deliveries 5.5 hours off.
 */
public final class CourierBTranslator implements MessageTranslator {

    private static final String PARTNER = "courier-b";
    private static final ZoneId PARTNER_ZONE = ZoneId.of("Asia/Kolkata");
    // Built once and shared: DateTimeFormatter is immutable and thread-safe (post 1's lesson).
    // STRICT: by default (SMART) "30-02-2026" quietly becomes 28 February. We would rather reject it.
    private static final DateTimeFormatter SCAN_TIME = DateTimeFormatter.ofPattern("dd-MM-uuuu HH:mm:ss", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);

    @Override
    public String partner() {
        return PARTNER;
    }

    @Override
    public String mappingVersion() {
        return "courier-b@2026-12-29";
    }

    @Override
    public ShipmentEvent translate(Map<String, String> m, CorrectionLog fixes) {
        String scanType = required(m, "scan_type", PARTNER).toUpperCase(Locale.ROOT);
        Instant at;
        try {
            at = LocalDateTime.parse(required(m, "scan_time", PARTNER), SCAN_TIME).atZone(PARTNER_ZONE).toInstant();
        } catch (DateTimeParseException e) {
            throw new TranslationException(PARTNER + ": scan_time is not dd-MM-yyyy HH:mm:ss", e);
        }
        return new ShipmentEvent(
                required(m, "scan_id", PARTNER),
                PARTNER,
                fixes.trackingId(required(m, "waybill", PARTNER)),
                statusFor(scanType),
                at,
                fixes.location(m.get("city")),
                scanType);
    }

    static ShipmentStatus statusFor(String scanType) {
        return switch (scanType) {
            case "BKD" -> ShipmentStatus.BOOKED;
            case "PKD" -> ShipmentStatus.PICKED_UP;
            case "ITR", "HUB" -> ShipmentStatus.IN_TRANSIT;
            case "OFD" -> ShipmentStatus.OUT_FOR_DELIVERY;
            case "DLVD" -> ShipmentStatus.DELIVERED;
            case "UDLV" -> ShipmentStatus.DELIVERY_FAILED;
            case "RTO" -> ShipmentStatus.RETURN_TO_ORIGIN;
            case "RTD" -> ShipmentStatus.RETURNED;
            default -> ShipmentStatus.UNKNOWN;
        };
    }
}
