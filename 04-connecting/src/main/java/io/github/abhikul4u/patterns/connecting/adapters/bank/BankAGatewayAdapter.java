package io.github.abhikul4u.patterns.connecting.adapters.bank;

import io.github.abhikul4u.patterns.connecting.core.PaymentGateway;
import io.github.abhikul4u.patterns.connecting.vendor.banka.BankAClient;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/**
 * Adapter: makes Bank A's string-map SDK look like our {@link PaymentGateway} port.
 *
 * <p>All of Bank A's quirks live here and nowhere else: field names, rupees as text, and response
 * codes. If Bank A changes its SDK, this one class changes.
 */
public final class BankAGatewayAdapter implements PaymentGateway {

    /** Codes that mean "try again later" rather than "the customer was declined". */
    private static final Set<String> RETRYABLE = Set.of("91", "96");

    private final BankAClient client;

    public BankAGatewayAdapter(BankAClient client) {
        this.client = client;
    }

    @Override
    public String name() {
        return "bank-a";
    }

    @Override
    public GatewayResult charge(String paymentId, long amountPaise) {
        // Translate our paise into Bank A's rupee text, exactly: 49900 -> "499.00".
        String rupees = BigDecimal.valueOf(amountPaise, 2).toPlainString();
        Map<String, String> response = client.submitTxn(Map.of(
                "TXN_AMT", rupees,
                "MERCH_REF", paymentId,
                "CURRENCY", "356"));                       // ISO 4217 numeric code for INR
        String code = response.getOrDefault("RESP_CODE", "");
        if ("00".equals(code)) {
            return new GatewayResult.Approved(response.get("RRN"));
        }
        if (RETRYABLE.contains(code)) {
            return new GatewayResult.Unavailable("bank-a " + code);
        }
        return new GatewayResult.Declined(reasonFor(code), "bank-a " + code + " " + response.getOrDefault("RESP_MSG", ""));
    }

    /** Bank A's ISO 8583-style codes, mapped once, here. */
    private static DeclineReason reasonFor(String code) {
        return switch (code) {
            case "51" -> DeclineReason.INSUFFICIENT_FUNDS;
            case "61" -> DeclineReason.LIMIT_EXCEEDED;
            case "05" -> DeclineReason.DO_NOT_HONOR;
            case "30" -> DeclineReason.INVALID_REQUEST;
            default -> DeclineReason.OTHER;
        };
    }
}
