package io.github.abhikul4u.patterns.connecting.notify;

import java.util.Objects;

/**
 * Bridge, abstraction side: what we want to tell the customer.
 *
 * <p>A message holds a channel and asks it about its limits, so it can choose a short or a full
 * wording. Neither side knows the other's concrete classes.
 */
public abstract class Message {

    private final Channel channel;

    protected Message(Channel channel) {
        this.channel = Objects.requireNonNull(channel, "channel");
    }

    /** The text for a channel that can carry at most {@code maxLength} characters. */
    protected abstract String render(int maxLength);

    public final void sendTo(String recipient) {
        channel.deliver(recipient, render(channel.maxLength()));
    }

    /** One-time password. Same short text everywhere, and it never includes the amount's details. */
    public static final class Otp extends Message {
        private final String code;

        public Otp(Channel channel, String code) {
            super(channel);
            this.code = code;
        }

        @Override
        protected String render(int maxLength) {
            return code + " is your OTP for this payment. Valid for 5 minutes. Never share it with anyone.";
        }
    }

    /** A receipt: a one-line summary where space is short, the full receipt where it isn't. */
    public static final class Receipt extends Message {
        private final String orderId;
        private final String amount;
        private final String itemsDetail;

        public Receipt(Channel channel, String orderId, String amount, String itemsDetail) {
            super(channel);
            this.orderId = orderId;
            this.amount = amount;
            this.itemsDetail = itemsDetail;
        }

        @Override
        protected String render(int maxLength) {
            String full = "Payment received for order " + orderId + ": " + amount + ".\n" + itemsDetail
                    + "\nThank you for shopping with us.";
            return full.length() <= maxLength
                    ? full
                    : "Paid " + amount + " for order " + orderId + ". Full receipt in the app.";
        }
    }

    /** A refund alert, worded the same on every channel. */
    public static final class RefundAlert extends Message {
        private final String orderId;
        private final String amount;

        public RefundAlert(Channel channel, String orderId, String amount) {
            super(channel);
            this.orderId = orderId;
            this.amount = amount;
        }

        @Override
        protected String render(int maxLength) {
            return "Refund of " + amount + " for order " + orderId + " started. It reaches your account in 5-7 working days.";
        }
    }
}
