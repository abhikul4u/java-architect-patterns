package io.github.abhikul4u.patterns.connecting.vendor.bankb;

import java.math.BigDecimal;

/**
 * A second, newer bank SDK with a completely different style: typed records, BigDecimal rupees,
 * a status enum and exceptions for outages.
 */
public class BankBApi {

    private volatile boolean outage;

    /** Test hook standing in for the bank's maintenance windows. */
    public void simulateOutage(boolean outage) { this.outage = outage; }

    public enum Status { APPROVED, DECLINED }

    public record ChargeRequest(String reference, BigDecimal amountRupees, String currency) { }

    public record ChargeResult(Status status, String transactionId, String declineReason) { }

    public static class BankBUnavailableException extends RuntimeException {
        private static final long serialVersionUID = 1L;
        public BankBUnavailableException(String message) { super(message); }
    }

    public ChargeResult charge(ChargeRequest request) {
        if (outage) {
            throw new BankBUnavailableException("bank B maintenance window");
        }
        if (request.amountRupees().compareTo(new BigDecimal("50000")) > 0) {
            return new ChargeResult(Status.DECLINED, null, "LIMIT_EXCEEDED");
        }
        return new ChargeResult(Status.APPROVED, "B-" + request.reference(), null);
    }
}
