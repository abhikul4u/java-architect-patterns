package io.github.abhikul4u.patterns.undo.ledger;

/**
 * A Memento of the books after a given log sequence. It holds a private deep copy, and
 * {@link #restore()} hands out a fresh copy, so nobody can change a snapshot after it was
 * taken. Recovery starts from the latest snapshot and replays only the commands after it.
 */
public final class Snapshot {

    public static final Snapshot EMPTY = new Snapshot(0, new Books());

    private final long sequence;
    private final Books books;

    Snapshot(long sequence, Books books) {
        this.sequence = sequence;
        this.books = books.copy();
    }

    /** The last log sequence included in this snapshot. */
    public long sequence() {
        return sequence;
    }

    public Books restore() {
        return books.copy();
    }
}
