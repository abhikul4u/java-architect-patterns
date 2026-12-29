package io.github.abhikul4u.patterns.creating.family;

/** The sandbox family: test endpoints, test behavior, no real money. */
final class SandboxIntegrations implements PartnerIntegrations {

    private static final String ENV = "sandbox";
    private static final String BASE = "https://sandbox.bank-a.example";

    @Override public String environment() { return ENV; }

    @Override public PaymentGateway gateway() {
        return new PaymentGateway() {
            public String environment() { return ENV; }
            public String charge(String paymentId, long amountPaise) { return BASE + "/charge/" + paymentId; }
        };
    }

    @Override public RefundService refunds() {
        return new RefundService() {
            public String environment() { return ENV; }
            public String refund(String paymentId, long amountPaise) { return BASE + "/refund/" + paymentId; }
        };
    }

    @Override public SettlementReader settlements() {
        return new SettlementReader() {
            public String environment() { return ENV; }
            public String settlementFileUrl(String date) { return BASE + "/settlements/" + date + ".csv"; }
        };
    }
}
