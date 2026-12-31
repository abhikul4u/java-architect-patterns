package io.github.abhikul4u.patterns.undo.classic;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;

/**
 * The classic undoable Command: each edit remembers what it replaced, so undo puts back one
 * value instead of a whole card. Memory per step is one entry, whatever the card's size.
 */
public final class RateEdits {

    /** One edit to the rate card that knows how to take itself back. */
    public static final class SetRate {
        private final String category;
        private final int newRate;
        private Integer previous;
        private boolean done;

        public SetRate(String category, int newRate) {
            this.category = Objects.requireNonNull(category);
            this.newRate = newRate;
        }

        void execute(RateCard card) {
            if (done) throw new IllegalStateException("already executed");
            Integer before = card.rate(category);
            card.set(category, newRate); // validates first; on failure nothing is recorded
            previous = before;
            done = true;
        }

        void undo(RateCard card) {
            if (!done) throw new IllegalStateException("not executed");
            if (previous == null) card.remove(category);
            else card.set(category, previous);
            done = false;
        }
    }

    private final RateCard card;
    private final Deque<SetRate> done = new ArrayDeque<>();
    private final Deque<SetRate> undone = new ArrayDeque<>();

    public RateEdits(RateCard card) {
        this.card = Objects.requireNonNull(card);
    }

    public void apply(SetRate edit) {
        edit.execute(card);
        done.push(edit);
        undone.clear();
    }

    public boolean undo() {
        if (done.isEmpty()) return false;
        SetRate edit = done.pop();
        edit.undo(card);
        undone.push(edit);
        return true;
    }

    public boolean redo() {
        if (undone.isEmpty()) return false;
        SetRate edit = undone.pop();
        edit.execute(card);
        done.push(edit);
        return true;
    }
}
