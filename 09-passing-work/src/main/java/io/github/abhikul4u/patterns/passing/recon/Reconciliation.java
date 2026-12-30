package io.github.abhikul4u.patterns.passing.recon;

import io.github.abhikul4u.patterns.passing.pipeline.Pipeline;

import java.time.Clock;
import java.util.Map;

/** Assembles the reconciliation pipeline. Build a new one per file: the dedupe filter has state. */
public final class Reconciliation {

    public static final int MAX_AGE_DAYS = 90;

    private Reconciliation() {}

    public static Pipeline<String, Matched> forOneFile(Clock clock, Map<String, Long> ledger) {
        return Pipeline.from(new ParseLine())
                .then(new ValidateRecord(clock, MAX_AGE_DAYS))
                .then(new DedupeByUtr())
                .then(new MatchLedger(ledger));
    }
}
