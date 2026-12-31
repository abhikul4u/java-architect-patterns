package io.github.abhikul4u.patterns.undo.editor;

import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * The originator: it owns the draft, and it alone can make and read a {@link Memento}.
 * Because the settings are immutable, a memento is a reference to an old value, not a copy.
 */
public final class SettingsEditor {

    /**
     * Opaque to everyone but the editor: no accessor, so the history can store it but not read it.
     * It remembers which editor made it, so one merchant's draft can't be restored into another's.
     */
    public static final class Memento {
        private final SettingsEditor owner;
        private final SettlementSettings state;

        private Memento(SettingsEditor owner, SettlementSettings state) {
            this.owner = owner;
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
        return new Memento(this, current);
    }

    public void restore(Memento memento) {
        Objects.requireNonNull(memento, "memento");
        if (memento.owner != this) throw new IllegalArgumentException("memento belongs to another editor");
        current = memento.state;
    }
}
