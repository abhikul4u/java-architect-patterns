package io.github.abhikul4u.patterns.passing.approval;

/** One level in the approval route: a role and the largest refund it may approve, in paise. */
public record Approver(String role, long limitPaise) {
    public Approver {
        if (role == null || role.isBlank()) throw new IllegalArgumentException("role is required");
        if (limitPaise <= 0) throw new IllegalArgumentException("limit must be positive");
    }
}
