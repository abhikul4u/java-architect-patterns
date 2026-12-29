package io.github.abhikul4u.patterns.connecting.checkout;

import io.github.abhikul4u.patterns.connecting.core.Payment;
import io.github.abhikul4u.patterns.connecting.core.PaymentService;
import io.github.abhikul4u.patterns.connecting.notify.Channel;
import io.github.abhikul4u.patterns.connecting.notify.Message;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Facade: one simple call for the mobile app, hiding inventory, payment and notification.
 *
 * <p>A facade simplifies; it does not own business rules. It coordinates the steps and undoes
 * earlier ones when a later one fails (release the stock if the payment fails). When that
 * coordination grows complicated or spans services, it becomes a saga (post 21).
 *
 * <p>Two production rules a facade must follow:
 * <ul>
 *   <li><b>Safe to call again.</b> A client told "try again" will try again, and a double tap
 *       sends two requests. A confirmed order returns its earlier result, and a request for an
 *       order already in progress gets IN_PROGRESS instead of a second reservation.</li>
 *   <li><b>Side effects after payment must not fail the order.</b> If the receipt can't be sent,
 *       the customer has still paid; reporting failure would invite a retry. The receipt is queued
 *       for a later attempt (an outbox, post 20) and the order is confirmed.</li>
 * </ul>
 */
public final class CheckoutFacade {

    public enum Outcome { CONFIRMED, OUT_OF_STOCK, PAYMENT_DECLINED, TRY_AGAIN_LATER, IN_PROGRESS }

    public record Result(Outcome outcome, String paymentId) { }

    private static final Result IN_FLIGHT = new Result(Outcome.IN_PROGRESS, null);

    private final Inventory inventory;
    private final PaymentService payments;
    private final Channel receiptChannel;
    private final Map<String, Result> byOrder = new ConcurrentHashMap<>();
    private final List<String> receiptsToRetry = new CopyOnWriteArrayList<>();

    public CheckoutFacade(Inventory inventory, PaymentService payments, Channel receiptChannel) {
        this.inventory = Objects.requireNonNull(inventory);
        this.payments = Objects.requireNonNull(payments);
        this.receiptChannel = Objects.requireNonNull(receiptChannel);
    }

    public Result placeOrder(String orderId, String sku, int quantity, long unitPricePaise, String customer) {
        Result earlier = byOrder.putIfAbsent(orderId, IN_FLIGHT);   // atomic: one caller wins
        if (earlier != null) {
            return earlier;                                         // confirmed result, or IN_PROGRESS
        }
        Result result = null;
        try {
            result = place(orderId, sku, quantity, unitPricePaise, customer);
            return result;
        } finally {
            if (result != null && result.outcome() == Outcome.CONFIRMED) {
                byOrder.put(orderId, result);                       // remember: retries get the same answer
            } else {
                byOrder.remove(orderId);                            // not confirmed, or failed: allow a new attempt
            }
        }
    }

    private Result place(String orderId, String sku, int quantity, long unitPricePaise, String customer) {
        if (!inventory.reserve(sku, quantity)) {
            return new Result(Outcome.OUT_OF_STOCK, null);
        }
        long total = Math.multiplyExact(unitPricePaise, quantity);
        Payment payment = payments.pay(orderId, total);
        switch (payment.status()) {
            case APPROVED -> {
                String amount = "Rs. " + BigDecimal.valueOf(total, 2).toPlainString();   // "Rs." keeps SMS in GSM-7
                try {
                    new Message.Receipt(receiptChannel, orderId, amount, quantity + " x " + sku).sendTo(customer);
                } catch (RuntimeException e) {
                    receiptsToRetry.add(orderId);                   // never fail a paid order over a receipt
                }
                return new Result(Outcome.CONFIRMED, payment.paymentId());
            }
            case DECLINED -> {
                inventory.release(sku, quantity);                   // compensate the earlier step
                return new Result(Outcome.PAYMENT_DECLINED, payment.paymentId());
            }
            default -> {
                inventory.release(sku, quantity);
                return new Result(Outcome.TRY_AGAIN_LATER, payment.paymentId());
            }
        }
    }

    /** Receipts that couldn't be sent yet; a background job would retry them. */
    public List<String> receiptsToRetry() {
        return List.copyOf(receiptsToRetry);
    }
}
