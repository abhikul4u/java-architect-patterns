package io.github.abhikul4u.patterns.integrating.contract;

import java.util.Set;

/** The contracts we publish to each courier. Kept next to the translators they describe. */
public final class Contracts {

    private Contracts() {
    }

    public static final ConsumerContract COURIER_A = new ConsumerContract("courier-a",
            Set.of("id", "awb", "status_code", "ts"), "status_code",
            Set.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10"));

    public static final ConsumerContract COURIER_B = new ConsumerContract("courier-b",
            Set.of("scan_id", "waybill", "scan_type", "scan_time"), "scan_type",
            Set.of("BKD", "PKD", "ITR", "HUB", "OFD", "DLVD", "UDLV", "RTO", "RTD"));

    /** Version 2 only: new partners integrate on v2; v1 is accepted but no longer offered. */
    public static final ConsumerContract COURIER_C_V2 = new ConsumerContract("courier-c",
            Set.of("event_id", "tracking_number", "status", "time"), "status",
            Set.of("CREATED", "PICKED_UP", "IN_TRANSIT", "OUT_FOR_DELIVERY", "DELIVERED",
                    "ATTEMPT_FAILED", "RTO_INITIATED", "RTO_DELIVERED"));
}
