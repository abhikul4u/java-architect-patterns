package io.github.abhikul4u.patterns.lookalikes.template;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;

/**
 * Template Method: every bank's settlement file is written in the same steps, in the same order,
 * with the same checks. Only the format of the header, the lines and the trailer differs by bank.
 *
 * <p>{@link #write} is {@code final}. A subclass fills in the format; it can't skip validation,
 * reorder the steps or forget the checksum. That makes the template a place to enforce policy, not
 * just to share code.
 */
public abstract class SettlementFileTemplate {

    protected static final DateTimeFormatter YYYYMMDD = DateTimeFormatter.BASIC_ISO_DATE;

    public final SettlementFile write(SettlementBatch batch) {
        BatchRules.check(batch);                                              // 1. validate, always, first
        List<SettlementLine> lines = batch.lines().stream()                   // 2. choose the lines
                .filter(l -> l.amountPaise() > 0 || includeZeroAmountLines())
                .toList();
        long total = lines.stream().mapToLong(SettlementLine::amountPaise).reduce(0, Math::addExact);
        StringBuilder out = new StringBuilder();
        out.append(header(batch, lines.size(), total)).append(lineEnd());     // 3. the bank's header
        for (SettlementLine line : lines) {
            out.append(line(line)).append(lineEnd());                         // 4. the bank's line format
        }
        out.append(trailer(batch, lines.size(), total)).append(lineEnd());    // 5. the bank's trailer
        String content = out.toString();
        return new SettlementFile(bankCode(), batch.batchId(), content, lines.size(), total, sha256(content)); // 6. checksum
    }

    protected abstract String bankCode();

    protected abstract String header(SettlementBatch batch, int lineCount, long totalPaise);

    protected abstract String line(SettlementLine line);

    protected abstract String trailer(SettlementBatch batch, int lineCount, long totalPaise);

    /** Hook: most banks reject zero-amount payouts, so they are left out unless a format says otherwise. */
    protected boolean includeZeroAmountLines() {
        return false;
    }

    /** Hook: the line ending, because some banks still require CRLF. */
    protected String lineEnd() {
        return "\n";
    }

    static String sha256(String content) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(content.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required on every Java platform", e);
        }
    }
}
