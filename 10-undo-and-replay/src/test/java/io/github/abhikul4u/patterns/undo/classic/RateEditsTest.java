package io.github.abhikul4u.patterns.undo.classic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RateEditsTest {

    @Test
    void aCommandThatRemembersWhatItReplacedUndoesExactly() {
        RateCard card = new RateCard();
        card.set("5411", 180);
        RateEdits edits = new RateEdits(card);

        edits.apply(new RateEdits.SetRate("5411", 150));
        edits.apply(new RateEdits.SetRate("7011", 200));
        assertThat(edits.undo()).isTrue();
        assertThat(card.rate("7011")).isNull();   // it didn't exist before, so undo removes it
        assertThat(edits.undo()).isTrue();
        assertThat(card.rate("5411")).isEqualTo(180);
        assertThat(edits.redo()).isTrue();
        assertThat(card.rate("5411")).isEqualTo(150);
    }

    @Test
    void anInvalidEditIsNotRecorded() {
        RateCard card = new RateCard();
        RateEdits edits = new RateEdits(card);
        assertThatThrownBy(() -> edits.apply(new RateEdits.SetRate("5411", 5_000))).hasMessageContaining("basis points");
        assertThat(edits.undo()).isFalse();
    }

    @Test
    void aSnapshotAndCommandUndoGiveTheSameCard() {
        RateCard a = new RateCard();
        RateCard b = new RateCard();
        for (int i = 0; i < 10_000; i++) { a.set("C" + i, i % 1_000); b.set("C" + i, i % 1_000); }

        RateCard.Snapshot before = a.snapshot();
        a.set("C42", 999);
        a.restore(before);

        RateEdits edits = new RateEdits(b);
        edits.apply(new RateEdits.SetRate("C42", 999));
        edits.undo();

        assertThat(a.rate("C42")).isEqualTo(b.rate("C42")).isEqualTo(42);
        assertThat(a.size()).isEqualTo(b.size()).isEqualTo(10_000);
    }
}
