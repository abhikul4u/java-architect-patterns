package io.github.abhikul4u.patterns.lookalikes.template;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SettlementFileTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 30);

    private static SettlementBatch batch(SettlementLine... lines) {
        long total = 0;
        for (SettlementLine l : lines) {
            total += Math.max(0, l.amountPaise());
        }
        return new SettlementBatch("B-20261230", DAY, total, List.of(lines));
    }

    private static final SettlementLine PUNE = new SettlementLine("L1", "M100001", "Annapurna Stores", "001122334455", 1_25_000_00L);
    private static final SettlementLine MUMBAI = new SettlementLine("L2", "M100002", "Sagar \"Tea\" House", "556677889900", 48_250_50L);
    private static final SettlementLine EMPTY = new SettlementLine("L3", "M100003", "Quiet Day Traders", "998877665544", 0);

    @Test
    void theCsvBankGetsItsFormat() {
        SettlementFile file = new CsvBankFile().write(batch(PUNE, MUMBAI, EMPTY));
        assertThat(file.content()).isEqualTo("""
                line_id,merchant_id,merchant_name,account,amount_paise
                "L1","M100001","Annapurna Stores","001122334455",12500000
                "L2","M100002","Sagar ""Tea"" House","556677889900",4825050
                "TOTAL","20261230","B-20261230",2,17325050
                """);
        assertThat(file.lineCount()).isEqualTo(2);
        assertThat(file.totalPaise()).isEqualTo(1_73_250_50L);
    }

    @Test
    void theFixedWidthBankGetsItsFormatWithCrlf() {
        SettlementFile file = new FixedWidthBankFile().write(batch(PUNE, MUMBAI));
        assertThat(file.content()).isEqualTo(
                "HB-20261230  20261230\r\n"
                + "DM100001001122334455      0000012500000\r\n"
                + "DM100002556677889900      0000004825050\r\n"
                + "T000002000000017325050\r\n");
    }

    @Test
    void aFormulaInAMerchantNameCantRunInASpreadsheet() {
        SettlementLine evil = new SettlementLine("L9", "M100009", "=HYPERLINK(\"http://x.example\",\"Refund\")", "123412341234", 100);
        String content = new CsvBankFile().write(batch(evil)).content();
        assertThat(content).contains("\"'=HYPERLINK(\"\"http://x.example\"\",\"\"Refund\"\")\"");
        assertThat(Fields.csv("+91 98765")).isEqualTo("\"'+91 98765\"");
        assertThat(Fields.csv("-5")).isEqualTo("\"'-5\"");
        assertThat(Fields.csv("@SUM(A1)")).isEqualTo("\"'@SUM(A1)\"");
        assertThat(Fields.csv("\n=1+1")).isEqualTo("\"'\n=1+1\"");
        assertThat(Fields.csv("\uFF1D1+1")).isEqualTo("\"'\uFF1D1+1\"");          // full-width equals
        assertThat(Fields.csv("Plain")).isEqualTo("\"Plain\"");
    }

    @Test
    void aFieldTooLongFailsInsteadOfBeingCut() {
        SettlementLine longAccount = new SettlementLine("L1", "M100001", "Annapurna Stores", "0011223344556677889", 100);
        assertThatThrownBy(() -> new FixedWidthBankFile().write(batch(longAccount)))
                .hasMessage("account is 19 characters; the field holds 18");
        SettlementLine newline = new SettlementLine("L1", "M100001", "Annapurna Stores", "0011\r\nD9999999", 100);
        assertThatThrownBy(() -> new FixedWidthBankFile().write(batch(newline)))
                .hasMessage("account contains a control character");
        assertThatThrownBy(() -> Fields.number(10_000_000_000_000L, 13, "amount"))
                .hasMessage("amount has 14 digits; the field holds 13");
    }

    @Test
    void everyBatchProblemIsFoundBeforeAnyByteIsWritten() {
        SettlementBatch bad = new SettlementBatch("B-1", DAY, 0, List.of(
                new SettlementLine("L1", "X1", "A", "", 100),
                new SettlementLine("L1", "M100002", "B", "556677889900", -5),
                new SettlementLine(" ", "M100003", "C", "998877665544", 10)));
        assertThatThrownBy(() -> new CsvBankFile().write(bad))
                .isInstanceOfSatisfying(InvalidBatchException.class, e -> assertThat(e.problems()).containsExactly(
                        "line L1 has an invalid merchant id", "line L1 has no account",
                        "duplicate line L1", "line L1 has a negative amount", "a line has no id"));
    }

    @Test
    void theLinesMustAddUpToTheLedgersControlTotal() {
        SettlementBatch off = new SettlementBatch("B-1", DAY, 1_25_000_01L, List.of(PUNE));
        assertThatThrownBy(() -> new FixedWidthBankFile().write(off))
                .hasMessageContaining("lines add up to 12500000 paise, but the control total is 12500001");
    }

    @Test
    void zeroAmountLinesAreLeftOutUnlessAFormatSaysOtherwise() {
        SettlementFileTemplate keepsZeros = new SettlementFileTemplate() {
            @Override protected String bankCode() { return "BANKZ"; }
            @Override protected String header(SettlementBatch b, int n, long t) { return "H" + n; }
            @Override protected String line(SettlementLine l) { return "D" + l.lineId(); }
            @Override protected String trailer(SettlementBatch b, int n, long t) { return "T" + t; }
            @Override protected boolean includeZeroAmountLines() { return true; }
        };
        assertThat(keepsZeros.write(batch(PUNE, EMPTY)).content()).isEqualTo("H2\nDL1\nDL3\nT12500000\n");
        assertThat(new CsvBankFile().write(batch(PUNE, EMPTY)).lineCount()).isEqualTo(1);
    }

    @Test
    void theChecksumIsOfTheExactBytesSent() {
        SettlementFile file = new CsvBankFile().write(batch(PUNE));
        assertThat(file.sha256()).isEqualTo(SettlementFileTemplate.sha256(file.content())).hasSize(64);
        SettlementFile other = new CsvBankFile().write(batch(MUMBAI));
        assertThat(other.sha256()).isNotEqualTo(file.sha256());
    }

    @Test
    void theTemplateAndTheCompositionVersionWriteTheSameBytes() {
        SettlementBatch b = batch(PUNE, MUMBAI, EMPTY);
        assertThat(new SettlementFileWriter().write(b, new CsvFormat())).isEqualTo(new CsvBankFile().write(b));
    }

    @Test
    void theStepsCantBeOverridden() throws NoSuchMethodException {
        assertThat(Modifier.isFinal(SettlementFileTemplate.class.getMethod("write", SettlementBatch.class).getModifiers())).isTrue();
    }
}
