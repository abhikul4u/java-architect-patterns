package io.github.abhikul4u.patterns.trees.change;

/** Someone else changed the tree since this caller read it. Re-read, re-check, retry. */
public final class StaleVersionException extends RuntimeException {

    public StaleVersionException(long expected, long actual) {
        super("tree is at version " + actual + ", not " + expected);
    }
}
