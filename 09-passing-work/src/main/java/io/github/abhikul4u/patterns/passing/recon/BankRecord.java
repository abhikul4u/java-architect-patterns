package io.github.abhikul4u.patterns.passing.recon;

import java.time.LocalDate;

/** One line of a bank's reconciliation file, parsed but not yet checked. Amounts are in paise. */
public record BankRecord(String utr, String orderRef, long amountPaise, LocalDate valueDate, Status status) {

    public enum Status { SUCCESS, FAILED }
}
