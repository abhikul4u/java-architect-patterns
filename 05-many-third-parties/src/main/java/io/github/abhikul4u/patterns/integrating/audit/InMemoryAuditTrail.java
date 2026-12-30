package io.github.abhikul4u.patterns.integrating.audit;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Thread-safe, append-only, in memory: enough for tests and examples. */
public final class InMemoryAuditTrail implements AuditTrail {

    private final ConcurrentLinkedQueue<AuditEntry> entries = new ConcurrentLinkedQueue<>();

    @Override
    public void record(AuditEntry entry) {
        entries.add(entry);
    }

    @Override
    public List<AuditEntry> forInbox(String inboxId) {
        return entries.stream().filter(e -> e.inboxId().equals(inboxId)).toList();
    }

    @Override
    public List<AuditEntry> forEvent(String partner, String eventId) {
        return entries.stream().filter(e -> e.partner().equals(partner) && e.eventId().equals(eventId)).toList();
    }

    @Override
    public List<AuditEntry> entries() {
        return List.copyOf(entries);
    }
}
