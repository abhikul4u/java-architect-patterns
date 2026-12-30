package io.github.abhikul4u.patterns.lookalikes.template;

import java.util.List;

/** The composition version of the template: same steps, same checks, the format passed in. */
public final class SettlementFileWriter {

    public SettlementFile write(SettlementBatch batch, FileFormat format) {
        BatchRules.check(batch);
        List<SettlementLine> lines = batch.lines().stream()
                .filter(l -> l.amountPaise() > 0 || format.includeZeroAmountLines())
                .toList();
        long total = lines.stream().mapToLong(SettlementLine::amountPaise).reduce(0, Math::addExact);
        StringBuilder out = new StringBuilder();
        out.append(format.header(batch, lines.size(), total)).append(format.lineEnd());
        for (SettlementLine line : lines) {
            out.append(format.line(line)).append(format.lineEnd());
        }
        out.append(format.trailer(batch, lines.size(), total)).append(format.lineEnd());
        String content = out.toString();
        return new SettlementFile(format.bankCode(), batch.batchId(), content, lines.size(), total,
                SettlementFileTemplate.sha256(content));
    }
}
