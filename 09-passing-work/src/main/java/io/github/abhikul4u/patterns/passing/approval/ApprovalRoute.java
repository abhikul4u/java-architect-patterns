package io.github.abhikul4u.patterns.passing.approval;

import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The classic Chain of Responsibility: a request goes up the levels until one can handle
 * it. Limits must rise strictly, an amount above the top level is refused, nobody
 * approves their own request, and every approval records when it was given. Approver ids
 * must come from the authenticated session, never from the request body.
 */
public final class ApprovalRoute {

    private final List<Approver> levels;
    private final Clock clock;

    private ApprovalRoute(List<Approver> levels, Clock clock) {
        this.levels = levels;
        this.clock = clock;
    }

    public static ApprovalRoute of(List<Approver> levels, Clock clock) {
        Objects.requireNonNull(clock, "clock");
        if (levels == null || levels.isEmpty()) throw new IllegalArgumentException("a route needs at least one level");
        Set<String> roles = new HashSet<>();
        long previous = 0;
        for (Approver level : levels) {
            Objects.requireNonNull(level, "level");
            if (!roles.add(level.role())) throw new IllegalArgumentException("duplicate role: " + level.role());
            if (level.limitPaise() <= previous) throw new IllegalArgumentException("limits must rise: " + level.role());
            previous = level.limitPaise();
        }
        return new ApprovalRoute(List.copyOf(levels), clock);
    }

    /** The lowest level that may approve this amount. */
    public Approver route(long amountPaise) {
        for (Approver level : levels) {
            if (amountPaise <= level.limitPaise()) return level;
        }
        throw new NoApproverException(amountPaise);
    }

    /** Records an approval if the approver's role is at or above the required level and is not the requester. */
    public ApprovalRecord approve(Refund refund, String approverId, String approverRole) {
        Objects.requireNonNull(refund, "refund");
        if (approverId == null || approverId.isBlank()) throw new IllegalArgumentException("approver is required");
        if (approverId.equals(refund.requestedBy())) throw new IllegalArgumentException("nobody approves their own refund");
        Approver required = route(refund.amountPaise());
        int requiredRank = levels.indexOf(required);
        int approverRank = rankOf(approverRole);
        if (approverRank < requiredRank) {
            throw new IllegalArgumentException(approverRole + " may not approve; needs " + required.role());
        }
        return new ApprovalRecord(refund.refundId(), refund.amountPaise(), required.role(), approverId, approverRole,
                clock.instant());
    }

    private int rankOf(String role) {
        for (int i = 0; i < levels.size(); i++) {
            if (levels.get(i).role().equals(role)) return i;
        }
        throw new IllegalArgumentException("unknown role: " + role);
    }
}
