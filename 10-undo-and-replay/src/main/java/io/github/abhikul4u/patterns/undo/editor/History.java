package io.github.abhikul4u.patterns.undo.editor;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * The caretaker: undo and redo stacks of mementos it can't look inside. A new edit clears the
 * redo stack, and the undo stack keeps only the most recent {@code limit} steps.
 */
public final class History {

    private final SettingsEditor editor;
    private final int limit;
    private final Deque<SettingsEditor.Memento> undo = new ArrayDeque<>();
    private final Deque<SettingsEditor.Memento> redo = new ArrayDeque<>();

    public History(SettingsEditor editor, int limit) {
        if (limit < 1) throw new IllegalArgumentException("limit must be at least 1");
        this.editor = Objects.requireNonNull(editor);
        this.limit = limit;
    }

    public void edit(UnaryOperator<SettlementSettings> change) {
        SettingsEditor.Memento before = editor.save();
        editor.change(change); // throws on an invalid edit, before the history is touched
        undo.push(before);
        if (undo.size() > limit) undo.removeLast();
        redo.clear();
    }

    public boolean undo() {
        if (undo.isEmpty()) return false;
        redo.push(editor.save());
        editor.restore(undo.pop());
        return true;
    }

    public boolean redo() {
        if (redo.isEmpty()) return false;
        undo.push(editor.save());
        if (undo.size() > limit) undo.removeLast();
        editor.restore(redo.pop());
        return true;
    }

    public int undoDepth() {
        return undo.size();
    }

    public int redoDepth() {
        return redo.size();
    }
}
