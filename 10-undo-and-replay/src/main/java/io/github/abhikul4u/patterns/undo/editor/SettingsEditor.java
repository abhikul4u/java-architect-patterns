package io.github.abhikul4u.patterns.undo.editor;

import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * The originator: it owns the draft, and it alone can make and read a {@link Memento}.
 * Because the settings are immutable, a memento is a reference to an old value, not a copy.
 */
public final class SettingsEditor {

    /** Opaque to everyone but the editor: no accessor, so the history can store it but not read it. */
    public static final class Memento {
        private final SettlementSettings state;

        private Memento(SettlementSettings state) {
            this.state = state;
        }
    }

    private SettlementSettings current;

    public SettingsEditor(SettlementSettings initial) {
        this.current = Objects.requireNonNull(initial);
    }

    public SettlementSettings current() {
        return current;
    }

    /** Applies an edit. An edit that breaks a rule throws, and the draft stays as it was. */
    public void change(UnaryOperator<SettlementSettings> edit) {
        current = Objects.requireNonNull(edit.apply(current), "an edit must return settings");
    }

    public Memento save() {
        return new Memento(current);
    }

    public void restore(Memento memento) {
        current = Objects.requireNonNull(memento, "memento").state;
    }
}
