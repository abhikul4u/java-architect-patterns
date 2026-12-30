package io.github.abhikul4u.patterns.trees.walk;

import io.github.abhikul4u.patterns.trees.SampleTrees;
import io.github.abhikul4u.patterns.trees.model.Node;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TreesTest {

    @Test
    void depthFirstVisitsANodeThenItsSubtreesLeftToRight() {
        assertThat(ids(Trees.depthFirst(SampleTrees.chain()))).containsExactly(
                "E-1", "R-S", "S-BLR-1", "T-4", "R-W", "S-MUM-1", "T-3", "S-PUN-1", "T-1", "T-2");
    }

    @Test
    void breadthFirstVisitsLevelByLevel() {
        assertThat(ids(Trees.breadthFirst(SampleTrees.chain()))).containsExactly(
                "E-1", "R-S", "R-W", "S-BLR-1", "S-MUM-1", "S-PUN-1", "T-4", "T-3", "T-1", "T-2");
    }

    @Test
    void aFinishedIteratorSaysSo() {
        Iterator<Node> it = Trees.depthFirst(SampleTrees.chain().children().getFirst().children().getFirst().children().getFirst());
        it.next();
        assertThat(it.hasNext()).isFalse();
        assertThatThrownBy(it::next).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void theStreamIsLazySoAnEarlyMatchStopsTheWalk() {
        AtomicInteger seen = new AtomicInteger();
        var first = Trees.stream(SampleTrees.generated(50, 50, 4, 7))
                .peek(n -> seen.incrementAndGet())
                .filter(n -> n.id().equals("T-0-0-0"))
                .findFirst();

        assertThat(first).isPresent();
        assertThat(seen.get()).isEqualTo(4);   // E-1, R-0, S-0-0, T-0-0-0, out of 12,551 nodes
    }

    private static List<String> ids(Iterator<Node> it) {
        List<String> ids = new ArrayList<>();
        it.forEachRemaining(n -> ids.add(n.id()));
        return ids;
    }
}
