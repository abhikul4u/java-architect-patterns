package io.github.abhikul4u.patterns.trees.walk;

import io.github.abhikul4u.patterns.trees.SampleTrees;
import io.github.abhikul4u.patterns.trees.model.Group;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Why the walks keep their own stack. A corrupted or malicious hierarchy 100,000 levels deep
 * overflows a recursive walk; the iterative one doesn't care. The recursive call runs on a thread
 * with a small, fixed stack so the result doesn't depend on the JVM's default stack size.
 */
class DeepTreeTest {

    private static final int DEPTH = 100_000;

    @Test
    void theIterativeWalkHandlesAnyDepth() {
        Group deep = SampleTrees.deepChain(DEPTH);
        assertThat(Trees.settledPaise(deep)).isEqualTo(7_00L);
    }

    @Test
    void theRecursiveCompositeOverflowsTheStack() throws InterruptedException {
        Group deep = SampleTrees.deepChain(DEPTH);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread thread = new Thread(null, () -> {
            try {
                deep.settledPaise();
            } catch (Throwable t) {
                failure.set(t);
            }
        }, "small-stack", 256 * 1024);
        thread.start();
        thread.join();

        assertThat(failure.get()).isInstanceOf(StackOverflowError.class);
    }
}
