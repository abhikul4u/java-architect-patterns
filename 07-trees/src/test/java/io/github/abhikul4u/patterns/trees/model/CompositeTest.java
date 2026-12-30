package io.github.abhikul4u.patterns.trees.model;

import io.github.abhikul4u.patterns.trees.SampleTrees;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CompositeTest {

    @Test
    void theSameQuestionWorksOnATerminalAStoreARegionAndTheEnterprise() {
        Group enterprise = SampleTrees.chain();
        Group west = (Group) enterprise.children().get(1);
        Store pune = (Store) west.children().get(1);

        assertThat(pune.children().getFirst().settledPaise()).isEqualTo(1_00_000_00L);
        assertThat(pune.settledPaise()).isEqualTo(1_50_000_00L);
        assertThat(west.settledPaise()).isEqualTo(3_50_000_00L);
        assertThat(enterprise.settledPaise()).isEqualTo(3_50_000_00L);
    }

    @Test
    void childrenCantBeChangedFromOutside() {
        List<Branch> children = new ArrayList<>(SampleTrees.chain().children());
        Group group = new Group("G", "G", children);
        children.clear();

        assertThat(group.children()).hasSize(2);
        assertThatThrownBy(() -> group.children().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void duplicateChildIdsAreRefused() {
        Store store = new Store("S-1", "Store", "Pune", List.of());
        assertThatThrownBy(() -> new Group("G", "G", List.of(store, store)))
                .hasMessageContaining("duplicate child S-1");
        Terminal t = new Terminal("T-1", "T", 0, 0, true);
        assertThatThrownBy(() -> new Store("S-1", "Store", "Pune", List.of(t, t)))
                .hasMessageContaining("duplicate terminal T-1");
    }

    @Test
    void siblingsAreKeptInIdOrderWhateverOrderTheyArriveIn() {
        Store b = new Store("S-B", "B", "Pune", List.of());
        Store a = new Store("S-A", "A", "Pune", List.of());
        assertThat(new Group("G", "G", List.of(b, a))).isEqualTo(new Group("G", "G", List.of(a, b)));
        assertThat(new Group("G", "G", List.of(b, a)).children()).extracting(Node::id).containsExactly("S-A", "S-B");
    }

    @Test
    void negativeTotalsAreRefused() {
        assertThatThrownBy(() -> new Terminal("T-1", "T", -1, 0, true)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void overflowIsAnErrorNotAWrap() {
        Terminal huge = new Terminal("T-1", "T", Long.MAX_VALUE, 1, true);
        Terminal one = new Terminal("T-2", "T", 1, 1, true);
        Store store = new Store("S-1", "Store", "Pune", List.of(huge, one));
        assertThatThrownBy(store::settledPaise).isInstanceOf(ArithmeticException.class);
    }
}
