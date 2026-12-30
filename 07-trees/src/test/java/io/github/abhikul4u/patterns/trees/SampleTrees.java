package io.github.abhikul4u.patterns.trees;

import io.github.abhikul4u.patterns.trees.build.NodeRow;
import io.github.abhikul4u.patterns.trees.model.Branch;
import io.github.abhikul4u.patterns.trees.model.Group;
import io.github.abhikul4u.patterns.trees.model.Store;
import io.github.abhikul4u.patterns.trees.model.Terminal;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Test trees: a small chain you can reason about by hand, and generated ones for the rest. */
public final class SampleTrees {

    private SampleTrees() {
    }

    /**
     * <pre>
     * E-1 Annapurna Retail
     * ├── R-S South
     * │   └── S-BLR-1 Bengaluru HSR  (T-4 ₹0 inactive)
     * └── R-W West
     *     ├── S-MUM-1 Mumbai Andheri (T-3 ₹2,00,000 active)
     *     └── S-PUN-1 Pune FC Road   (T-1 ₹1,00,000 active, T-2 ₹50,000 active)
     * </pre>
     * Siblings are in id order, because the model keeps them that way.
     */
    public static Group chain() {
        Store pune = new Store("S-PUN-1", "Pune FC Road", "Pune", List.of(
                new Terminal("T-1", "Counter 1", 1_00_000_00L, 420, true),
                new Terminal("T-2", "Counter 2", 50_000_00L, 180, true)));
        Store mumbai = new Store("S-MUM-1", "Mumbai Andheri", "Mumbai", List.of(
                new Terminal("T-3", "Counter 1", 2_00_000_00L, 610, true)));
        Store bengaluru = new Store("S-BLR-1", "Bengaluru HSR", "Bengaluru", List.of(
                new Terminal("T-4", "Counter 1", 0, 0, false)));
        return new Group("E-1", "Annapurna Retail", List.of(
                new Group("R-W", "West", List.of(pune, mumbai)),
                new Group("R-S", "South", List.of(bengaluru))));
    }

    /** The same chain as database rows, deliberately out of order. */
    public static List<NodeRow> chainRows() {
        return List.of(
                NodeRow.terminal("T-3", "S-MUM-1", "Counter 1", 2_00_000_00L, 610, true),
                NodeRow.store("S-PUN-1", "R-W", "Pune FC Road", "Pune"),
                NodeRow.group("R-S", "E-1", "South"),
                NodeRow.terminal("T-1", "S-PUN-1", "Counter 1", 1_00_000_00L, 420, true),
                NodeRow.group("E-1", null, "Annapurna Retail"),
                NodeRow.store("S-BLR-1", "R-S", "Bengaluru HSR", "Bengaluru"),
                NodeRow.terminal("T-2", "S-PUN-1", "Counter 2", 50_000_00L, 180, true),
                NodeRow.group("R-W", "E-1", "West"),
                NodeRow.store("S-MUM-1", "R-W", "Mumbai Andheri", "Mumbai"),
                NodeRow.terminal("T-4", "S-BLR-1", "Counter 1", 0, 0, false));
    }

    /** regions x storesPerRegion x terminalsPerStore, with random but reproducible totals. */
    public static Group generated(int regions, int storesPerRegion, int terminalsPerStore, long seed) {
        Random random = new Random(seed);
        List<Branch> regionNodes = new ArrayList<>();
        for (int r = 0; r < regions; r++) {
            List<Branch> stores = new ArrayList<>();
            for (int s = 0; s < storesPerRegion; s++) {
                List<Terminal> terminals = new ArrayList<>();
                for (int t = 0; t < terminalsPerStore; t++) {
                    terminals.add(new Terminal("T-" + r + "-" + s + "-" + t, "Counter " + t,
                            random.nextLong(0, 5_00_000_00L), random.nextInt(0, 2_000), random.nextInt(10) != 0));
                }
                stores.add(new Store("S-" + r + "-" + s, "Store " + s, "City " + r, terminals));
            }
            regionNodes.add(new Group("R-" + r, "Region " + r, stores));
        }
        return new Group("E-1", "Enterprise", regionNodes);
    }

    /** A chain of groups {@code depth} levels deep with one store and terminal at the bottom. */
    public static Group deepChain(int depth) {
        Branch cur = new Store("S-deep", "Deep store", "Pune", List.of(new Terminal("T-deep", "Counter", 7_00L, 1, true)));
        for (int i = depth; i >= 1; i--) {
            cur = new Group("G-" + i, "Level " + i, List.of(cur));
        }
        return (Group) cur;
    }
}
