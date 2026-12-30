package io.github.abhikul4u.patterns.lookalikes.template;

/**
 * The same variation as {@link SettlementFileTemplate}, by composition instead of inheritance: the
 * format is an object passed in, the steps live in {@link SettlementFileWriter}. Structurally this
 * is a Strategy, which is the point of this post: the shapes look alike.
 */
public interface FileFormat {

    String bankCode();

    String header(SettlementBatch batch, int lineCount, long totalPaise);

    String line(SettlementLine line);

    String trailer(SettlementBatch batch, int lineCount, long totalPaise);

    default boolean includeZeroAmountLines() {
        return false;
    }

    default String lineEnd() {
        return "\n";
    }
}
