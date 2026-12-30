package io.github.abhikul4u.patterns.lookalikes.template;

/** One payout to one merchant in a settlement batch. */
public record SettlementLine(String lineId, String merchantId, String merchantName, String accountRef, long amountPaise) {
}
