package io.github.abhikul4u.patterns.lookalikes.strategy;

import java.time.LocalDate;
import java.util.Objects;

/** A payment to price. Amounts are in paise, as everywhere in this repository (post 3). */
public record Payment(String id, LocalDate date, long amountPaise, Method method, Network network) {

    public enum Method { UPI, DEBIT_CARD, CREDIT_CARD, NET_BANKING }

    /** The card network; {@code NONE} for UPI and net banking. */
    public enum Network { NONE, RUPAY, VISA, MASTERCARD }

    public Payment {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(network, "network");
        if (amountPaise <= 0) {
            throw new IllegalArgumentException("amount must be positive: " + id);
        }
        boolean card = method == Method.DEBIT_CARD || method == Method.CREDIT_CARD;
        if (card == (network == Network.NONE)) {
            throw new IllegalArgumentException("cards need a network and other methods must not have one: " + id);
        }
    }
}
