package io.github.abhikul4u.patterns.passing.recon;

import io.github.abhikul4u.patterns.passing.pipeline.Filter;
import io.github.abhikul4u.patterns.passing.pipeline.Result;

import java.util.Map;

/** Compares each record with the amount our ledger expects for that order. */
public final class MatchLedger implements Filter<BankRecord, Matched> {

    private final Map<String, Long> expectedByOrder;

    public MatchLedger(Map<String, Long> expectedByOrder) {
        this.expectedByOrder = Map.copyOf(expectedByOrder);
    }

    @Override public String name() { return "match"; }

    @Override
    public Result<Matched> apply(BankRecord r) {
        Long expected = expectedByOrder.get(r.orderRef());
        if (expected == null) return Result.reject("no such order in ledger");
        if (expected != r.amountPaise()) return Result.reject("amount differs from ledger");
        return Result.ok(new Matched(r.orderRef(), r.utr(), r.amountPaise()));
    }
}
