package io.github.abhikul4u.patterns.lookalikes.template;

/** A bank that takes fixed-width records: H header, D detail, T trailer, CRLF. Illustrative format. */
public final class FixedWidthBankFile extends SettlementFileTemplate {

    @Override
    protected String bankCode() {
        return "BANKB";
    }

    @Override
    protected String header(SettlementBatch batch, int lineCount, long totalPaise) {
        return "H" + Fields.text(batch.batchId(), 12, "batch id") + batch.valueDate().format(YYYYMMDD);
    }

    @Override
    protected String line(SettlementLine line) {
        return "D" + Fields.text(line.merchantId(), 7, "merchant id")
                + Fields.text(line.accountRef(), 18, "account")
                + Fields.number(line.amountPaise(), 13, "amount");
    }

    @Override
    protected String trailer(SettlementBatch batch, int lineCount, long totalPaise) {
        return "T" + Fields.number(lineCount, 6, "line count") + Fields.number(totalPaise, 15, "total");
    }

    @Override
    protected String lineEnd() {
        return "\r\n";
    }
}
