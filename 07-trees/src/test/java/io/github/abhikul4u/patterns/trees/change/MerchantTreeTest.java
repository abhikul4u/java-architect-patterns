package io.github.abhikul4u.patterns.trees.change;

import io.github.abhikul4u.patterns.trees.SampleTrees;
import io.github.abhikul4u.patterns.trees.access.AccessDeniedException;
import io.github.abhikul4u.patterns.trees.access.Scope;
import io.github.abhikul4u.patterns.trees.access.ScopedReader;
import io.github.abhikul4u.patterns.trees.access.TreeIndex;
import io.github.abhikul4u.patterns.trees.model.Group;
import io.github.abhikul4u.patterns.trees.model.Node;
import io.github.abhikul4u.patterns.trees.ops.Fees;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MerchantTreeTest {

    private static final Instant NOW = Instant.parse("2026-12-14T06:30:00Z");
    private final Scope admin = new Scope("ops.admin", Set.of("E-1"));
    private final MerchantTree tree = new MerchantTree(SampleTrees.chain(), Clock.fixed(NOW, ZoneOffset.UTC), 8);

    @Test
    void aMoveCopiesOnlyThePathsAndSharesEverythingElse() {
        Group before = tree.current().root();
        Group after = tree.move(admin, "S-MUM-1", "R-S", 1).root();

        Group southBefore = (Group) before.children().get(0);
        Group westBefore = (Group) before.children().get(1);     // [S-MUM-1, S-PUN-1]
        Group southAfter = (Group) after.children().get(0);      // [S-BLR-1, S-MUM-1]
        Group westAfter = (Group) after.children().get(1);       // [S-PUN-1]
        assertThat(westAfter).isNotSameAs(westBefore);                                          // on a path: copied
        assertThat(southAfter).isNotSameAs(southBefore);                                        // on a path: copied
        assertThat(westAfter.children().getFirst()).isSameAs(westBefore.children().getLast());  // Pune: shared
        assertThat(southAfter.children().getLast()).isSameAs(westBefore.children().getFirst()); // Mumbai itself: shared
        assertThat(southAfter.children().getFirst()).isSameAs(southBefore.children().getFirst()); // Bengaluru: shared
    }

    @Test
    void readersOfTheOldVersionStillSeeAWholeOldTree() {
        MerchantTree.Version v1 = tree.current();
        tree.move(admin, "S-MUM-1", "R-S", 1);

        assertThat(v1.index().parentOf("S-MUM-1")).contains("R-W");
        assertThat(v1.root().settledPaise()).isEqualTo(tree.current().root().settledPaise());
        assertThat(Fees.monthlyFee(v1.root())).isEqualTo(Fees.monthlyFee(tree.current().root()));
    }

    @Test
    void accessFollowsTheStoreToItsNewRegion() {
        Scope westManager = new Scope("west.manager", Set.of("R-W"));
        assertThat(new ScopedReader(tree.current().index()).find(westManager, "T-3").id()).isEqualTo("T-3");

        tree.move(admin, "S-MUM-1", "R-S", 1);

        assertThatThrownBy(() -> new ScopedReader(tree.current().index()).find(westManager, "T-3"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void everyMoveIsAuditedWithWhoFromWhereAndTheVersion() {
        tree.move(admin, "S-MUM-1", "R-S", 1);
        tree.move(admin, "S-MUM-1", "R-W", 2);

        assertThat(tree.audit()).containsExactly(
                new MoveRecord(2, NOW, "ops.admin", "S-MUM-1", "R-W", "R-S"),
                new MoveRecord(3, NOW, "ops.admin", "S-MUM-1", "R-S", "R-W"));
    }

    @Test
    void concurrentMovesAllLandAndTheAuditIsInVersionOrder() throws InterruptedException {
        MerchantTree big = new MerchantTree(SampleTrees.generated(4, 10, 1, 3), Clock.systemUTC(), 8);
        List<Thread> threads = new java.util.ArrayList<>();
        for (int r = 0; r < 4; r++) {
            int region = r;
            threads.add(Thread.ofVirtual().start(() -> {
                for (int s = 0; s < 10; s++) {
                    String store = "S-" + region + "-" + s;
                    String target = "R-" + ((region + 1) % 4);
                    while (true) {
                        try {
                            big.move(admin, store, target, big.current().number());
                            break;
                        } catch (StaleVersionException retry) {
                            // someone else moved first: re-read and try again
                        }
                    }
                }
            }));
        }
        for (Thread t : threads) {
            t.join();
        }

        assertThat(big.current().number()).isEqualTo(41);
        assertThat(big.audit()).extracting(MoveRecord::version)
                .containsExactlyElementsOf(java.util.stream.LongStream.rangeClosed(2, 41).boxed().toList());
        assertThat(big.current().index().parentOf("S-0-7")).contains("R-1");
        assertThat(big.current().index().parentOf("S-3-2")).contains("R-0");
    }

    @Test
    void aStaleVersionIsRefusedAndNotAudited() {
        tree.move(admin, "S-MUM-1", "R-S", 1);

        assertThatThrownBy(() -> tree.move(admin, "S-PUN-1", "R-S", 1)).isInstanceOf(StaleVersionException.class);
        assertThat(tree.audit()).hasSize(1);
        assertThat(tree.current().number()).isEqualTo(2);
    }

    @Test
    void aCallerMustSeeBothEnds() {
        Scope westManager = new Scope("west.manager", Set.of("R-W"));
        assertThatThrownBy(() -> tree.move(westManager, "S-MUM-1", "R-S", 1)).isInstanceOf(AccessDeniedException.class);
        assertThat(tree.audit()).isEmpty();
    }

    @Test
    void movesThatWouldBreakTheTreeAreRefused() {
        assertThatThrownBy(() -> tree.move(admin, "R-W", "E-1", 1)).hasMessageContaining("already under");
        assertThatThrownBy(() -> tree.move(admin, "E-1", "R-W", 1)).hasMessageContaining("root can't be moved");
        assertThatThrownBy(() -> tree.move(admin, "T-1", "R-S", 1)).hasMessageContaining("is a terminal");
        assertThatThrownBy(() -> tree.move(admin, "S-MUM-1", "S-PUN-1", 1)).hasMessageContaining("is not a group");
        assertThatThrownBy(() -> tree.move(admin, "S-MUM-1", "R-GONE", 1)).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void aGroupCantMoveUnderItsOwnSubtree() {
        Group withChild = new Group("E-1", "E", List.of(
                new Group("R-W", "West", List.of(new Group("R-W-N", "West North", List.of())))));
        MerchantTree t = new MerchantTree(withChild, Clock.systemUTC(), 8);
        assertThatThrownBy(() -> t.move(admin, "R-W", "R-W-N", 1)).hasMessageContaining("under its own subtree");
    }

    @Test
    void aMoveThatWouldExceedTheDepthLimitIsRefused() {
        Group south = (Group) SampleTrees.chain().children().get(0);
        Group nested = new Group("E-1", "E", List.of(
                new Group("R-W", "West", List.of(new Group("R-W-N", "West North", List.of()))),
                south));
        MerchantTree t = new MerchantTree(nested, Clock.systemUTC(), 4);
        // South (3 levels: region, store, terminal) under R-W-N (depth 3) would reach depth 6.
        assertThatThrownBy(() -> t.move(admin, "R-S", "R-W-N", 1)).hasMessageContaining("6 levels deep; the limit is 4");
        assertThat(t.current().number()).isEqualTo(1);
    }

    @Test
    void theNewIndexMatchesTheNewTree() {
        TreeIndex idx = tree.move(admin, "S-MUM-1", "R-S", 1).index();
        assertThat(idx.pathFromRoot("T-3")).containsExactly("E-1", "R-S", "S-MUM-1", "T-3");
        Node mumbai = idx.find("S-MUM-1").orElseThrow();
        assertThat(mumbai.settledPaise()).isEqualTo(2_00_000_00L);
    }
}
