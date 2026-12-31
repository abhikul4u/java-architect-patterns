package io.github.abhikul4u.patterns.undo.editor;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Modifier;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HistoryTest {

    private final SettlementSettings start = new SettlementSettings(PayoutSchedule.DAILY, 100_00, "tok_8f3k2m9q", 0);
    private final SettingsEditor editor = new SettingsEditor(start);
    private final History history = new History(editor, 50);

    @Test
    void undoAndRedoWalkBackAndForward() {
        history.edit(s -> s.withSchedule(PayoutSchedule.WEEKLY));
        history.edit(s -> s.withReserve(10));

        assertThat(history.undo()).isTrue();
        assertThat(editor.current().reservePercent()).isZero();
        assertThat(history.undo()).isTrue();
        assertThat(editor.current()).isEqualTo(start);
        assertThat(history.undo()).isFalse();

        assertThat(history.redo()).isTrue();
        assertThat(editor.current().schedule()).isEqualTo(PayoutSchedule.WEEKLY);
    }

    @Test
    void aNewEditClearsRedo() {
        history.edit(s -> s.withReserve(10));
        history.undo();
        history.edit(s -> s.withMinimumPayout(500_00));
        assertThat(history.redoDepth()).isZero();
        assertThat(history.redo()).isFalse();
    }

    @Test
    void anInvalidEditLeavesTheDraftAndTheHistoryAlone() {
        history.edit(s -> s.withReserve(10));
        assertThatThrownBy(() -> history.edit(s -> s.withReserve(80))).hasMessageContaining("0 to 50");
        assertThatThrownBy(() -> history.edit(s -> s.withBankAccount("50100123456789"))).hasMessageContaining("vault token");
        assertThat(editor.current().reservePercent()).isEqualTo(10);
        assertThat(history.undoDepth()).isEqualTo(1);
    }

    @Test
    void historyKeepsOnlyTheMostRecentSteps() {
        History short3 = new History(editor, 3);
        for (int i = 1; i <= 10; i++) {
            int minimum = i * 100_00;
            short3.edit(s -> s.withMinimumPayout(minimum));
        }
        assertThat(short3.undoDepth()).isEqualTo(3);
        while (short3.undo()) { }
        assertThat(editor.current().minimumPayoutPaise()).isEqualTo(7 * 100_00);
    }

    @Test
    void theCaretakerCanStoreAMementoButNotReadIt() {
        Class<SettingsEditor.Memento> type = SettingsEditor.Memento.class;
        assertThat(Arrays.stream(type.getDeclaredMethods()).filter(m -> Modifier.isPublic(m.getModifiers()))).isEmpty();
        assertThat(Arrays.stream(type.getDeclaredConstructors()).filter(c -> Modifier.isPublic(c.getModifiers()))).isEmpty();
    }

    @Test
    void aMementoCanNotBeRestoredIntoAnotherMerchantsEditor() {
        SettingsEditor other = new SettingsEditor(new SettlementSettings(PayoutSchedule.MONTHLY, 0, "tok_77aa88bb", 20));
        SettingsEditor.Memento mine = editor.save();
        assertThatThrownBy(() -> other.restore(mine)).hasMessageContaining("another editor");
        assertThat(other.current().schedule()).isEqualTo(PayoutSchedule.MONTHLY);
    }

    @Test
    void aMementoOfImmutableSettingsIsTheOldValueItself() {
        SettlementSettings before = editor.current();
        history.edit(s -> s.withReserve(5));
        history.undo();
        assertThat(editor.current()).isSameAs(before); // no copy was made
    }
}
