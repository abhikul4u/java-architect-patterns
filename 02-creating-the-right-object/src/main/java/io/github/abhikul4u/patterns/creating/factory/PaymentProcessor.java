package io.github.abhikul4u.patterns.creating.factory;

/**
 * What every payment method can do. Callers depend on this, never on a concrete class.
 *
 * <p>Sealed: the set of processors is closed and known to the compiler. That turns
 * "someone forgot to handle the new method" from a production incident into a compile error
 * (see {@link PaymentProcessors#forMethod}).
 */
public sealed interface PaymentProcessor
        permits PaymentProcessor.Upi, PaymentProcessor.Card, PaymentProcessor.NetBanking, PaymentProcessor.Wallet {

    PaymentMethod method();

    /** Fee in paise for this amount. Rules are simplified; post 3 covers money done properly. */
    long feePaise(long amountPaise);

    /** UPI: no merchant fee in this example. */
    record Upi() implements PaymentProcessor {
        public PaymentMethod method() { return PaymentMethod.UPI; }
        public long feePaise(long amountPaise) { return 0; }
    }

    /** Cards: a percentage fee in basis points, rounded half up. */
    record Card(int rateBasisPoints) implements PaymentProcessor {
        public Card {
            if (rateBasisPoints < 0 || rateBasisPoints > 1_000) {
                throw new IllegalArgumentException("card rate must be 0 to 1000 basis points");
            }
        }
        public PaymentMethod method() { return PaymentMethod.CARD; }
        public long feePaise(long amountPaise) { return Math.floorDiv(amountPaise * rateBasisPoints + 5_000, 10_000); }
    }

    /** Net banking: a flat fee per payment. */
    record NetBanking(long flatFeePaise) implements PaymentProcessor {
        public PaymentMethod method() { return PaymentMethod.NET_BANKING; }
        public long feePaise(long amountPaise) { return flatFeePaise; }
    }

    /** Wallets: percentage with a cap. */
    record Wallet(int rateBasisPoints, long capPaise) implements PaymentProcessor {
        public PaymentMethod method() { return PaymentMethod.WALLET; }
        public long feePaise(long amountPaise) {
            return Math.min(capPaise, Math.floorDiv(amountPaise * rateBasisPoints + 5_000, 10_000));
        }
    }
}
