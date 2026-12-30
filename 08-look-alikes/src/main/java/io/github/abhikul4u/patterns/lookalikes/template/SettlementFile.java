package io.github.abhikul4u.patterns.lookalikes.template;

/**
 * A written file, with what the audit log keeps about it: counts, total and a SHA-256 of the exact
 * bytes sent. The account numbers inside the content are never logged; the hash proves which file
 * went out without repeating them.
 */
public record SettlementFile(String bankCode, String batchId, String content, int lineCount, long totalPaise, String sha256) {
}
