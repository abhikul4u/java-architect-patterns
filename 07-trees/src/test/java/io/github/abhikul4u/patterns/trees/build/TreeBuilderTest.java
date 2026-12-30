package io.github.abhikul4u.patterns.trees.build;

import io.github.abhikul4u.patterns.trees.SampleTrees;
import io.github.abhikul4u.patterns.trees.model.Group;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TreeBuilderTest {

    private final TreeBuilder builder = new TreeBuilder(8, 100_000);

    @Test
    void rowsInAnyOrderBuildTheSameTree() {
        Group built = builder.build(SampleTrees.chainRows());
        assertThat(built).isEqualTo(SampleTrees.chain());
    }

    @Test
    void everyProblemIsReportedInOnePass() {
        List<NodeRow> rows = new ArrayList<>(SampleTrees.chainRows());
        rows.add(NodeRow.terminal("T-9", "R-W", "Counter 9", 0, 0, true));            // terminal straight under a region
        rows.add(NodeRow.store("S-9", "R-GONE", "Ghost", "Nagpur"));      // parent doesn't exist
        rows.add(NodeRow.terminal("T-1", "S-MUM-1", "Counter 2", 0, 0, true));         // duplicate id
        rows.add(NodeRow.group("E-2", null, "Second root"));              // two roots
        rows.add(NodeRow.store("S-10", "R-S", "No city", " "));           // missing city
        rows.add(NodeRow.terminal("T-11", "S-BLR-1", "Counter 2", -5, 0, true));      // negative

        assertThatThrownBy(() -> builder.build(rows))
                .isInstanceOfSatisfying(TreeValidationException.class, e -> assertThat(e.problems()).containsExactlyInAnyOrder(
                        "TERMINAL T-9 can't sit under GROUP R-W",
                        "S-9 points to missing parent R-GONE",
                        "duplicate id T-1",
                        "two roots: E-1 and E-2",
                        "store S-10 has no city",
                        "terminal T-11 has negative totals"));
    }

    @Test
    void aCycleIsFoundEvenThoughEveryRowHasAValidParent() {
        List<NodeRow> rows = new ArrayList<>(SampleTrees.chainRows());
        rows.add(NodeRow.group("G-A", "G-B", "A"));    // A under B, B under A: each row looks fine alone
        rows.add(NodeRow.group("G-B", "G-A", "B"));

        assertThatThrownBy(() -> builder.build(rows))
                .isInstanceOfSatisfying(TreeValidationException.class, e -> assertThat(e.problems()).singleElement()
                        .asString().contains("2 row(s) not reachable from the root").contains("[G-A, G-B]"));
    }

    @Test
    void aTreeTooDeepIsRefusedWhileWalkingNotAfter() {
        List<NodeRow> rows = new ArrayList<>();
        rows.add(NodeRow.group("G-0", null, "Root"));
        for (int i = 1; i <= 1_000_000; i++) {
            rows.add(NodeRow.group("G-" + i, "G-" + (i - 1), "Level " + i));
        }
        assertThatThrownBy(() -> new TreeBuilder(8, 2_000_000).build(rows))
                .hasMessageContaining("G-8 is 9 levels deep; the limit is 8");
    }

    @Test
    void tooManyRowsIsRefusedBeforeAnyWork() {
        assertThatThrownBy(() -> new TreeBuilder(8, 5).build(SampleTrees.chainRows()))
                .hasMessageContaining("10 rows is over the limit of 5");
    }

    @Test
    void rowsWithoutAKindOrANameAreRefused() {
        List<NodeRow> rows = new ArrayList<>(SampleTrees.chainRows());
        rows.add(new NodeRow("S-12", "R-S", null, "No kind", "Chennai", 0, 0, false));
        rows.add(NodeRow.store("S-13", "R-S", " ", "Chennai"));

        assertThatThrownBy(() -> builder.build(rows))
                .isInstanceOfSatisfying(TreeValidationException.class, e -> assertThat(e.problems())
                        .containsExactlyInAnyOrder("S-12 has no kind", "S-13 has no name"));
    }

    @Test
    void aRowThatIsItsOwnParentIsACycle() {
        List<NodeRow> rows = new ArrayList<>(SampleTrees.chainRows());
        rows.add(NodeRow.group("G-SELF", "G-SELF", "Self"));
        assertThatThrownBy(() -> builder.build(rows)).hasMessageContaining("not reachable from the root");
    }

    @Test
    void aRootThatIsNotAGroupIsRefused() {
        assertThatThrownBy(() -> builder.build(List.of(NodeRow.store("S-1", null, "Lonely", "Pune"))))
                .hasMessageContaining("root S-1 must be a group");
    }
}
