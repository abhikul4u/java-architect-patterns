package io.github.abhikul4u.patterns.passing.approval;

/** Who approved a refund, in which role, and which role the amount required. */
public record ApprovalRecord(String refundId, long amountPaise, String requiredRole,
                             String approverId, String approverRole) {}
