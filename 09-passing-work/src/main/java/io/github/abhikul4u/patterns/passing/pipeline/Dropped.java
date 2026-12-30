package io.github.abhikul4u.patterns.passing.pipeline;

/** An item that did not reach the end: its line number, the filter that stopped it, and why. */
public record Dropped(long line, String filter, Kind kind, String reason) {

    public enum Kind { SKIPPED, REJECTED }
}
