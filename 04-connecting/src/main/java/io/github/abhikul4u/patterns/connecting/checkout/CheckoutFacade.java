package io.github.abhikul4u.patterns.connecting.checkout;

import io.github.abhikul4u.patterns.connecting.core.Payment;
import io.github.abhikul4u.patterns.connecting.core.PaymentService;
import io.github.abhikul4u.patterns.connecting.notify.Channel;
import io.github.abhikul4u.patterns.connecting.notify.Message;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Facade: one simple call for the mobile app, hiding inventory, payment and notification.
 *
 * <p>A facade simplifies; it does not own business rules. It coordinates the steps and undoes
 * earlier ones when a later one fails (release the stock if the payment fails). When that
 * coordination grows complicated or spans services, it becomes a saga (post 21).
 */
public final class CheckoutFacade {

    public enum Outcome { CONFIRMED, OUT_OF_STOCK, PAYMENT_DECLINED, TRY_AGAIN_LATER }

    public record Result(Outcome outcome, String paymentId) { }

    private final Inventory inventory;
    private final PaymentService payments;
    private final Channel receiptChannel;

    public CheckoutFacade(Inventory inventory, PaymentService payments, Channel receiptChannel) {
        this.inventory = Objects.requireNonNull(inventory);
        this.payments = Objects.requireNonNull(payments);
        this.receiptChannel = Objects.requireNonNull(receiptChannel);
    }

    public Result placeOrder(String orderId, String sku, int quantity, long unitPricePaise, String customer) {
        if (!inventory.reserve(sku, quantity)) {
            return new Result(Outcome.OUT_OF_STOCK, null);
        }
        long total = Math.multiplyExact(unitPricePaise, quantity);
        Payment payment = payments.pay(orderId, total);
        switch (payment.status()) {
            case APPROVED -> {
                String amount = "Rs. " + BigDecimal.valueOf(total, 2).toPlainString();   // "Rs." keeps SMS in GSM-7
                new Message.Receipt(receiptChannel, orderId, amount, quantity + " x " + sku).sendTo(customer);
                return new Result(Outcome.CONFIRMED, payment.paymentId());
            }
            case DECLINED -> {
                inventory.release(sku, quantity);           // compensate the earlier step
                return new Result(Outcome.PAYMENT_DECLINED, payment.paymentId());
            }
            default -> {
                inventory.release(sku, quantity);
                return new Result(Outcome.TRY_AGAIN_LATER, payment.paymentId());
            }
        }
    }
}
