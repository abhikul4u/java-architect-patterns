package io.github.abhikul4u.patterns.lookalikes.template;

import java.time.LocalDate;
import java.util.List;

/**
 * A day's payouts for one bank, with the control total the ledger says it should add up to.
 * The file is written only if the lines add up to exactly that total.
 */
public record SettlementBatch(String batchId, LocalDate valueDate, long controlTotalPaise, List<SettlementLine> lines) {

    public SettlementBatch {
        lines = List.copyOf(lines);
    }
}
