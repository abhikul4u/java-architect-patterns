package io.github.abhikul4u.patterns.passing.recon;

import io.github.abhikul4u.patterns.passing.pipeline.Pipeline;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Map;

/**
 * Assembles the reconciliation pipeline. Build a new one per file: the dedupe and match
 * filters have state. Dates are judged in the bank's business time zone, not the server's:
 * at 00:30 in India, a payment dated today is still yesterday in UTC.
 */
public final class Reconciliation {

    public static final int MAX_AGE_DAYS = 90;
    public static final ZoneId BANK_ZONE = ZoneId.of("Asia/Kolkata");

    private Reconciliation() {}

    public static Pipeline<String, Matched> forOneFile(Clock clock, Map<String, Long> ledger) {
        return Pipeline.from(new ParseLine())
                .then(new ValidateRecord(clock.withZone(BANK_ZONE), MAX_AGE_DAYS))
                .then(new DedupeByUtr())
                .then(new MatchLedger(ledger));
    }
}
