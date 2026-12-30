package io.github.abhikul4u.patterns.passing.recon;

import io.github.abhikul4u.patterns.passing.pipeline.Filter;
import io.github.abhikul4u.patterns.passing.pipeline.Result;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Turns {@code utr,orderRef,amountPaise,yyyy-mm-dd,status} into a {@link BankRecord}.
 * It refuses long lines, control characters and anything outside printable ASCII before
 * doing any other work: {@code Long.parseLong} would otherwise accept digits from other
 * scripts, such as Devanagari, as an amount.
 */
public final class ParseLine implements Filter<String, BankRecord> {

    static final int MAX_LENGTH = 256;

    @Override public String name() { return "parse"; }

    @Override
    public Result<BankRecord> apply(String line) {
        if (line.length() > MAX_LENGTH) return Result.reject("line longer than " + MAX_LENGTH + " characters");
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c < 0x20 || c == 0x7f) return Result.reject("control character at position " + (i + 1));
            if (c > 0x7e) return Result.reject("non-ASCII character at position " + (i + 1));
        }
        String[] f = line.split(",", -1);
        if (f.length != 5) return Result.reject("expected 5 fields, found " + f.length);
        long amount;
        try {
            amount = Long.parseLong(f[2].trim());
        } catch (NumberFormatException e) {
            return Result.reject("amount is not a whole number of paise");
        }
        LocalDate date;
        try {
            date = LocalDate.parse(f[3].trim());
        } catch (DateTimeParseException e) {
            return Result.reject("date is not yyyy-mm-dd");
        }
        BankRecord.Status status = switch (f[4].trim()) {
            case "SUCCESS" -> BankRecord.Status.SUCCESS;
            case "FAILED" -> BankRecord.Status.FAILED;
            default -> null;
        };
        if (status == null) return Result.reject("unknown status");
        return Result.ok(new BankRecord(f[0].trim(), f[1].trim(), amount, date, status));
    }
}
