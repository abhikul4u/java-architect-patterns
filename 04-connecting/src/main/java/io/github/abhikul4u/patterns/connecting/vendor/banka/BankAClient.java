package io.github.abhikul4u.patterns.connecting.vendor.banka;

import java.util.Map;

/**
 * Stands in for a third-party bank SDK we don't own and can't change.
 *
 * <p>Its style is typical of older bank integrations: a map of string fields, amounts in rupees as
 * text, and two-character ISO 8583-style response codes ("00" approved, "51" insufficient funds,
 * "91" bank unavailable). Nothing in our domain should ever see these details.
 */
public class BankAClient {

    private volatile boolean outage;

    /** Test hook standing in for the bank's real outages. */
    public void simulateOutage(boolean outage) { this.outage = outage; }

    public Map<String, String> submitTxn(Map<String, String> fields) {
        String amount = fields.get("TXN_AMT");
        String ref = fields.get("MERCH_REF");
        if (amount == null || ref == null) {
            return Map.of("RESP_CODE", "30", "RESP_MSG", "FORMAT ERROR");
        }
        double rupees = Double.parseDouble(amount);          // the vendor's choice, not ours
        if (outage) {
            return Map.of("RESP_CODE", "91", "RESP_MSG", "ISSUER UNAVAILABLE");
        }
        if (rupees > 50_000) {
            return Map.of("RESP_CODE", "51", "RESP_MSG", "INSUFFICIENT FUNDS");
        }
        return Map.of("RESP_CODE", "00", "RESP_MSG", "APPROVED", "RRN", "A" + Math.abs(ref.hashCode()));
    }
}
