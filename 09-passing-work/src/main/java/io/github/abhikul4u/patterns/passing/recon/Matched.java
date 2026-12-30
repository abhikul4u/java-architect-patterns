package io.github.abhikul4u.patterns.passing.recon;

/** A bank record that agrees with our ledger. */
public record Matched(String orderRef, String utr, long amountPaise) {}
