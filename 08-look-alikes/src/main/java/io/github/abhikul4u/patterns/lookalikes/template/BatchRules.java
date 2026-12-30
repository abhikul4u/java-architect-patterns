package io.github.abhikul4u.patterns.lookalikes.template;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** The checks every settlement file must pass, whatever the bank's format. */
final class BatchRules {

    private static final Pattern MERCHANT_ID = Pattern.compile("M[0-9]{6}");

    private BatchRules() {
    }

    static void check(SettlementBatch batch) {
        List<String> problems = new ArrayList<>();
        if (batch.batchId() == null || batch.batchId().isBlank()) {
            problems.add("batch has no id");
        }
        if (batch.valueDate() == null) {
            problems.add("batch has no value date");
        }
        if (batch.lines().isEmpty()) {
            problems.add("batch has no lines");
        }
        Set<String> ids = new HashSet<>();
        long total = 0;
        for (SettlementLine line : batch.lines()) {
            if (line.lineId() == null || line.lineId().isBlank()) {
                problems.add("a line has no id");
            } else if (!ids.add(line.lineId())) {
                problems.add("duplicate line " + line.lineId());
            }
            if (line.merchantId() == null || !MERCHANT_ID.matcher(line.merchantId()).matches()) {
                problems.add("line " + line.lineId() + " has an invalid merchant id");
            }
            if (line.accountRef() == null || line.accountRef().isBlank()) {
                problems.add("line " + line.lineId() + " has no account");
            }
            if (line.amountPaise() < 0) {
                problems.add("line " + line.lineId() + " has a negative amount");
            } else {
                total = Math.addExact(total, line.amountPaise());
            }
        }
        if (problems.isEmpty() && total != batch.controlTotalPaise()) {
            problems.add("lines add up to " + total + " paise, but the control total is " + batch.controlTotalPaise());
        }
        if (!problems.isEmpty()) {
            throw new InvalidBatchException(problems);
        }
    }
}
