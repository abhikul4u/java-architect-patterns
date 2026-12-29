package io.github.abhikul4u.patterns.connecting.adapters.bank;

import io.github.abhikul4u.patterns.connecting.core.PaymentGateway;
import io.github.abhikul4u.patterns.connecting.vendor.bankb.BankBApi;

import java.math.BigDecimal;

/**
 * Adapter for Bank B: typed requests, BigDecimal rupees, and exceptions for outages.
 * Different shape, same port: the domain can't tell the two banks apart.
 */
public final class BankBGatewayAdapter implements PaymentGateway {

    private final BankBApi api;

    public BankBGatewayAdapter(BankBApi api) {
        this.api = api;
    }

    @Override
    public String name() {
        return "bank-b";
    }

    @Override
    public GatewayResult charge(String paymentId, long amountPaise) {
        try {
            BankBApi.ChargeResult result = api.charge(
                    new BankBApi.ChargeRequest(paymentId, BigDecimal.valueOf(amountPaise, 2), "INR"));
            return switch (result.status()) {
                case APPROVED -> new GatewayResult.Approved(result.transactionId());
                case DECLINED -> new GatewayResult.Declined(reasonFor(result.declineReason()), "bank-b " + result.declineReason());
            };
        } catch (BankBApi.BankBUnavailableException e) {
            // A vendor exception must not leak into the domain; translate it into our outcome.
            return new GatewayResult.Unavailable("bank-b " + e.getMessage());
        }
    }

    private static DeclineReason reasonFor(String bankReason) {
        return switch (bankReason == null ? "" : bankReason) {
            case "LIMIT_EXCEEDED" -> DeclineReason.LIMIT_EXCEEDED;
            case "INSUFFICIENT_BALANCE" -> DeclineReason.INSUFFICIENT_FUNDS;
            default -> DeclineReason.OTHER;
        };
    }
}
