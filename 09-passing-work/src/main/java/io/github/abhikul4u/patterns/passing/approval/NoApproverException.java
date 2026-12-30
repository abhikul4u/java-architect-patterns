package io.github.abhikul4u.patterns.passing.approval;

/** Nobody on the route may approve this amount. The request is refused, never approved by default. */
public final class NoApproverException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public NoApproverException(long amountPaise) {
        super("no approver for " + amountPaise + " paise");
    }
}
