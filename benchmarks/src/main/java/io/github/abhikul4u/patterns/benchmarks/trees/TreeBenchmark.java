package io.github.abhikul4u.patterns.benchmarks.trees;

import io.github.abhikul4u.patterns.trees.access.TreeIndex;
import io.github.abhikul4u.patterns.trees.change.Moves;
import io.github.abhikul4u.patterns.trees.model.Branch;
import io.github.abhikul4u.patterns.trees.model.Group;
import io.github.abhikul4u.patterns.trees.model.Store;
import io.github.abhikul4u.patterns.trees.model.Terminal;
import io.github.abhikul4u.patterns.trees.ops.FeeVisitor;
import io.github.abhikul4u.patterns.trees.ops.Fees;
import io.github.abhikul4u.patterns.trees.walk.Trees;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Claims in post 7, on one enterprise of 20 regions, 50 stores each and 4 terminals per store
 * (5,021 nodes): what a recursive Composite total costs next to an iterative walk; whether a
 * classic Visitor and a sealed {@code switch} differ; and what a move costs with path copying,
 * next to the full pass that rebuilding the parent index takes.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class TreeBenchmark {

    private Group root;
    private TreeIndex index;

    @Setup
    public void setUp() {
        Random random = new Random(42);
        List<Branch> regions = new ArrayList<>();
        for (int r = 0; r < 20; r++) {
            List<Branch> stores = new ArrayList<>();
            for (int s = 0; s < 50; s++) {
                List<Terminal> terminals = new ArrayList<>();
                for (int t = 0; t < 4; t++) {
                    terminals.add(new Terminal("T-" + r + "-" + s + "-" + t, "Counter " + t,
                            random.nextLong(0, 5_00_000_00L), random.nextInt(0, 2_000), random.nextInt(10) != 0));
                }
                stores.add(new Store("S-" + r + "-" + s, "Store " + s, "City " + r, terminals));
            }
            regions.add(new Group("R-" + r, "Region " + r, stores));
        }
        root = new Group("E-1", "Enterprise", regions);
        index = TreeIndex.of(root);
    }

    @Benchmark
    public long totalByRecursiveComposite() {
        return root.settledPaise();
    }

    @Benchmark
    public long totalByIterativeWalk() {
        return Trees.settledPaise(root);
    }

    @Benchmark
    public long feeBySealedSwitch() {
        return Fees.monthlyFee(root);
    }

    @Benchmark
    public long feeByClassicVisitor() {
        return root.accept(new FeeVisitor());
    }

    @Benchmark
    public Group moveOneStoreByPathCopying() {
        return Moves.move(index, "S-3-17", "R-11", 8);
    }

    @Benchmark
    public TreeIndex rebuildParentIndex() {
        return TreeIndex.of(root);
    }
}
