package io.github.abhikul4u.patterns.passing.pipeline;

import java.util.List;

/**
 * The outcome of one run. {@link #balanced()} is the control check: every item read is
 * either accepted or dropped with a reason.
 */
public record Run<O>(long read, List<O> accepted, List<Dropped> dropped) {

    public Run {
        accepted = List.copyOf(accepted);
        dropped = List.copyOf(dropped);
    }

    public long skipped() {
        return dropped.stream().filter(d -> d.kind() == Dropped.Kind.SKIPPED).count();
    }

    public long rejected() {
        return dropped.stream().filter(d -> d.kind() == Dropped.Kind.REJECTED).count();
    }

    public boolean balanced() {
        return read == accepted.size() + dropped.size();
    }
}
