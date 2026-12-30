package io.github.abhikul4u.patterns.integrating.audit;

import java.util.List;

/**
 * An append-only record of everything that happened to partner messages: received, rejected,
 * parked, applied, ignored as a duplicate or as late, sent for review.
 *
 * <p>There is deliberately no update or delete. In production this is a table the service can
 * insert into but not update, or a log shipped to write-once storage (S3 Object Lock, Azure
 * immutable blob storage, Google Cloud Storage bucket lock), with a retention period agreed with
 * compliance.
 */
public interface AuditTrail {

    void record(AuditEntry entry);

    /** Everything that happened to one partner message, oldest first. */
    List<AuditEntry> forInbox(String inboxId);

    /** Everything that happened to one partner event, oldest first, across retries and resends. */
    List<AuditEntry> forEvent(String partner, String eventId);

    /** A read-only copy of the whole trail, oldest first. */
    List<AuditEntry> entries();
}
