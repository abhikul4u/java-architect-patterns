package io.github.abhikul4u.patterns.passing.recon;

import io.github.abhikul4u.patterns.passing.pipeline.Filter;
import io.github.abhikul4u.patterns.passing.pipeline.Result;

import java.util.HashMap;
import java.util.Map;

/**
 * Skips a line repeated with the same UTR, and rejects a UTR that comes back with
 * different details: that is not a repeat but a conflict a person must look at. A
 * stateful filter: one instance per file, one thread at a time. Never run copies of it in
 * parallel, or duplicates slip through. Across files and days, the seen UTRs belong in
 * the database, with a unique key.
 */
public final class DedupeByUtr implements Filter<BankRecord, BankRecord> {

    private final Map<String, BankRecord> seen = new HashMap<>();

    @Override public String name() { return "dedupe"; }

    @Override
    public Result<BankRecord> apply(BankRecord r) {
        BankRecord earlier = seen.putIfAbsent(r.utr(), r);
        if (earlier == null) return Result.ok(r);
        return earlier.equals(r) ? Result.skip("duplicate UTR") : Result.reject("UTR reused with different details");
    }
}
