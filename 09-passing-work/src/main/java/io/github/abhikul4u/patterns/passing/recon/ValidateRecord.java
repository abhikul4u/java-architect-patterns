package io.github.abhikul4u.patterns.passing.recon;

import io.github.abhikul4u.patterns.passing.pipeline.Filter;
import io.github.abhikul4u.patterns.passing.pipeline.Result;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.regex.Pattern;

/** Business rules for one record. Failed payments are skipped on purpose; bad data is rejected. */
public final class ValidateRecord implements Filter<BankRecord, BankRecord> {

    private static final Pattern UTR = Pattern.compile("[A-Z0-9]{12,22}");
    private static final Pattern ORDER = Pattern.compile("ORD[0-9]{8}");

    private final Clock clock;
    private final int maxAgeDays;

    public ValidateRecord(Clock clock, int maxAgeDays) {
        if (maxAgeDays < 1) throw new IllegalArgumentException("maxAgeDays must be at least 1");
        this.clock = Objects.requireNonNull(clock);
        this.maxAgeDays = maxAgeDays;
    }

    @Override public String name() { return "validate"; }

    @Override
    public Result<BankRecord> apply(BankRecord r) {
        if (!UTR.matcher(r.utr()).matches()) return Result.reject("UTR format");
        if (!ORDER.matcher(r.orderRef()).matches()) return Result.reject("order reference format");
        if (r.amountPaise() <= 0) return Result.reject("amount must be positive");
        LocalDate today = LocalDate.now(clock);
        if (r.valueDate().isAfter(today)) return Result.reject("value date in the future");
        if (r.valueDate().isBefore(today.minusDays(maxAgeDays))) return Result.reject("value date older than " + maxAgeDays + " days");
        if (r.status() == BankRecord.Status.FAILED) return Result.skip("failed at bank");
        return Result.ok(r);
    }
}
