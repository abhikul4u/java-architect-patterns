package io.github.abhikul4u.patterns.passing.chain;

/** What one check did with one payment, for the audit trail. */
public record Step(String check, Outcome outcome, String detail) {

    public enum Outcome { PASSED, STOPPED, ERROR }
}
