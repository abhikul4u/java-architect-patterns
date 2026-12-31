package io.github.abhikul4u.patterns.undo.editor;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * A merchant's settlement settings, as edited on the dashboard. Immutable: every edit makes a
 * new value. The bank account is a token from the vault, never the account number, so a
 * snapshot of these settings never holds the number either.
 */
public record SettlementSettings(PayoutSchedule schedule, long minimumPayoutPaise,
                                 String bankAccountToken, int reservePercent) {

    private static final Pattern TOKEN = Pattern.compile("tok_[a-z0-9]{8,32}");

    public SettlementSettings {
        Objects.requireNonNull(schedule, "schedule");
        if (minimumPayoutPaise < 0) throw new IllegalArgumentException("minimum payout can't be negative");
        if (bankAccountToken == null || !TOKEN.matcher(bankAccountToken).matches()) {
            throw new IllegalArgumentException("bank account must be a vault token, not an account number");
        }
        if (reservePercent < 0 || reservePercent > 50) throw new IllegalArgumentException("reserve must be 0 to 50 percent");
    }

    public SettlementSettings withSchedule(PayoutSchedule s) { return new SettlementSettings(s, minimumPayoutPaise, bankAccountToken, reservePercent); }

    public SettlementSettings withMinimumPayout(long paise) { return new SettlementSettings(schedule, paise, bankAccountToken, reservePercent); }

    public SettlementSettings withBankAccount(String token) { return new SettlementSettings(schedule, minimumPayoutPaise, token, reservePercent); }

    public SettlementSettings withReserve(int percent) { return new SettlementSettings(schedule, minimumPayoutPaise, bankAccountToken, percent); }
}
