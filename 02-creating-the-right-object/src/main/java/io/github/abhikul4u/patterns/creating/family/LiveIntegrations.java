package io.github.abhikul4u.patterns.creating.family;

import java.util.concurrent.atomic.AtomicLong;

/** The live family: real endpoints. Only ever created as a whole. */
final class LiveIntegrations implements PartnerIntegrations {

    private static final Environment ENV = Environment.LIVE;
    private static final String BASE = "https://api.bank-a.example";
    private final AtomicLong sequence = new AtomicLong();

    @Override public Environment environment() { return ENV; }

    @Override public PaymentGateway gateway() {
        return new PaymentGateway() {
            public Environment environment() { return ENV; }
            public String charge(String orderId, long amountPaise) {
                return ENV.idPrefix() + "pay_" + sequence.incrementAndGet();   // for example live_pay_1
            }
        };
    }

    @Override public RefundService refunds() {
        return new RefundService() {
            public Environment environment() { return ENV; }
            public String refund(String paymentId, long amountPaise) {
                ENV.requireOwnId(paymentId);              // never refund a payment from the other environment
                return BASE + "/refund/" + paymentId;
            }
        };
    }

    @Override public SettlementReader settlements() {
        return new SettlementReader() {
            public Environment environment() { return ENV; }
            public String settlementFileUrl(String date) { return BASE + "/settlements/" + date + ".csv"; }
        };
    }
}
