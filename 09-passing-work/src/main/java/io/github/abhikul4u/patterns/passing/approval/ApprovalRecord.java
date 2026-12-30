package io.github.abhikul4u.patterns.passing.approval;

import java.time.Instant;

/** Who approved a refund, when, in which role, and which role the amount required. */
public record ApprovalRecord(String refundId, long amountPaise, String requiredRole,
                             String approverId, String approverRole, Instant approvedAt) {}
