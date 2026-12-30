package io.github.abhikul4u.patterns.lookalikes.template;

import static io.github.abhikul4u.patterns.lookalikes.template.SettlementFileTemplate.YYYYMMDD;

/** {@link CsvBankFile}'s format as a {@link FileFormat}, for the composition version. */
public final class CsvFormat implements FileFormat {

    @Override
    public String bankCode() {
        return "BANKA";
    }

    @Override
    public String header(SettlementBatch batch, int lineCount, long totalPaise) {
        return "line_id,merchant_id,merchant_name,account,amount_paise";
    }

    @Override
    public String line(SettlementLine line) {
        return String.join(",", Fields.csv(line.lineId()), Fields.csv(line.merchantId()),
                Fields.csv(line.merchantName()), Fields.csv(line.accountRef()), Long.toString(line.amountPaise()));
    }

    @Override
    public String trailer(SettlementBatch batch, int lineCount, long totalPaise) {
        return String.join(",", Fields.csv("TOTAL"), Fields.csv(batch.valueDate().format(YYYYMMDD)),
                Fields.csv(batch.batchId()), Integer.toString(lineCount), Long.toString(totalPaise));
    }
}
