package io.github.abhikul4u.patterns.integrating.audit;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * One immutable line in the audit trail: what happened to one partner message, at one stage.
 *
 * <p>It records identifiers, outcomes and rule names, never the message body or personal data.
 * The body stays in the inbox under its own retention period; the entry carries its SHA-256, so
 * anyone can later prove which exact bytes an entry refers to.
 *
 * @param at             when it happened (our clock, UTC)
 * @param inboxId        the inbox item this entry is about; the thread that ties every stage together
 * @param partner        the partner, from the endpoint the message came through
 * @param stage          what happened
 * @param eventId        the partner's event id, once known (empty before parsing)
 * @param detail         a short reason or outcome, such as "401 rejected" or the parking reason
 * @param mappingVersion which translator version produced the canonical event (empty if none did)
 * @param corrections    names of the corrections applied, never the values
 */
public record AuditEntry(Instant at, String inboxId, String partner, Stage stage, String eventId,
                         String detail, String mappingVersion, List<String> corrections) {

    public enum Stage { REJECTED, RECEIVED, PARKED, APPLIED, DUPLICATE, OLDER_THAN_CURRENT, AFTER_FINAL_STATE, NEEDS_REVIEW }

    public AuditEntry {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(stage, "stage");
        inboxId = inboxId == null ? "" : inboxId;
        partner = partner == null ? "" : partner;
        eventId = eventId == null ? "" : eventId;
        detail = detail == null ? "" : detail;
        mappingVersion = mappingVersion == null ? "" : mappingVersion;
        corrections = List.copyOf(corrections);
    }
}
