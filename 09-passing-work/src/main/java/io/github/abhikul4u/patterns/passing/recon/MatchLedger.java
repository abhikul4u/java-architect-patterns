package io.github.abhikul4u.patterns.passing.recon;

import io.github.abhikul4u.patterns.passing.pipeline.Filter;
import io.github.abhikul4u.patterns.passing.pipeline.Result;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Compares each record with the amount our ledger expects for that order, and rejects a
 * second payment for an order already matched in this file: two UTRs for one order means
 * the customer may have paid twice. Stateful, like the dedupe filter: one per file.
 */
public final class MatchLedger implements Filter<BankRecord, Matched> {

    private final Map<String, Long> expectedByOrder;
    private final Set<String> matchedOrders = new HashSet<>();

    public MatchLedger(Map<String, Long> expectedByOrder) {
        this.expectedByOrder = Map.copyOf(expectedByOrder);
    }

    @Override public String name() { return "match"; }

    @Override
    public Result<Matched> apply(BankRecord r) {
        Long expected = expectedByOrder.get(r.orderRef());
        if (expected == null) return Result.reject("no such order in ledger");
        if (expected != r.amountPaise()) return Result.reject("amount differs from ledger");
        if (!matchedOrders.add(r.orderRef())) return Result.reject("order already matched in this file");
        return Result.ok(new Matched(r.orderRef(), r.utr(), r.amountPaise()));
    }
}
