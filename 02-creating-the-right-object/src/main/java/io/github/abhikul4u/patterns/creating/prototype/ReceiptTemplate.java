package io.github.abhikul4u.patterns.creating.prototype;

import java.util.ArrayList;
import java.util.List;

/**
 * Prototype: start from a configured template and copy it, instead of building from scratch.
 *
 * <p>Business need: each merchant has a receipt template (header, footer lines, GST number, logo
 * text). Building one involves loading settings; copying an existing one is cheap. Each receipt
 * then gets its own lines.
 *
 * <p>The trap is {@link Object#clone()}: it copies fields, so a copied template shares the same
 * {@code List} of lines with the original. {@link #shallowClone()} shows the bug on purpose.
 * {@link #copy()} is the fix: a copy method that copies mutable parts too.
 */
public final class ReceiptTemplate implements Cloneable {

    private final String merchantName;
    private final String gstin;
    private List<String> lines;   // mutable on purpose, to show the shallow-copy problem

    public ReceiptTemplate(String merchantName, String gstin, List<String> lines) {
        this.merchantName = merchantName;
        this.gstin = gstin;
        this.lines = new ArrayList<>(lines);
    }

    /** The bug: Object.clone copies the reference to the list, not the list. */
    public ReceiptTemplate shallowClone() {
        try {
            return (ReceiptTemplate) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    /** The fix: an explicit copy that duplicates every mutable part. Clear, checked, no Cloneable magic. */
    public ReceiptTemplate copy() {
        return new ReceiptTemplate(merchantName, gstin, lines);
    }

    public ReceiptTemplate addLine(String line) {
        lines.add(line);
        return this;
    }

    public List<String> lines() { return List.copyOf(lines); }
    public String merchantName() { return merchantName; }
    public String gstin() { return gstin; }
}
