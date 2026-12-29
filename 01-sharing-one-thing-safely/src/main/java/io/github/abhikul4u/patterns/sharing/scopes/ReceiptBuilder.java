package io.github.abhikul4u.patterns.sharing.scopes;

import java.util.ArrayList;
import java.util.List;

/**
 * A stateful helper: it collects lines for one receipt. Sharing one instance between requests
 * would mix two customers' receipts, so it must be a prototype: a new instance per use.
 */
public class ReceiptBuilder {

    private final List<String> lines = new ArrayList<>();

    public ReceiptBuilder add(String line) {
        lines.add(line);
        return this;
    }

    public String build() {
        return String.join("\n", lines);
    }

    public int lineCount() {
        return lines.size();
    }
}
