package io.github.abhikul4u.patterns.passing.recon;

import io.github.abhikul4u.patterns.passing.pipeline.Filter;
import io.github.abhikul4u.patterns.passing.pipeline.Result;

import java.util.HashSet;
import java.util.Set;

/**
 * Skips a UTR already seen in this file. A stateful filter: one instance per file, one
 * thread at a time. Never run copies of it in parallel, or duplicates slip through.
 * Across files and days, the seen set belongs in the database, with a unique key.
 */
public final class DedupeByUtr implements Filter<BankRecord, BankRecord> {

    private final Set<String> seen = new HashSet<>();

    @Override public String name() { return "dedupe"; }

    @Override
    public Result<BankRecord> apply(BankRecord r) {
        return seen.add(r.utr()) ? Result.ok(r) : Result.skip("duplicate UTR");
    }
}
