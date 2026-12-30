package io.github.abhikul4u.patterns.lookalikes.template;

/** A bank that takes CSV with a header row and a summary row. Illustrative format. */
public final class CsvBankFile extends SettlementFileTemplate {

    @Override
    protected String bankCode() {
        return "BANKA";
    }

    @Override
    protected String header(SettlementBatch batch, int lineCount, long totalPaise) {
        return "line_id,merchant_id,merchant_name,account,amount_paise";
    }

    @Override
    protected String line(SettlementLine line) {
        return String.join(",", Fields.csv(line.lineId()), Fields.csv(line.merchantId()),
                Fields.csv(line.merchantName()), Fields.csv(line.accountRef()), Long.toString(line.amountPaise()));
    }

    @Override
    protected String trailer(SettlementBatch batch, int lineCount, long totalPaise) {
        return String.join(",", Fields.csv("TOTAL"), Fields.csv(batch.valueDate().format(YYYYMMDD)),
                Fields.csv(batch.batchId()), Integer.toString(lineCount), Long.toString(totalPaise));
    }
}
