package io.github.abhikul4u.patterns.trees.ops;

import io.github.abhikul4u.patterns.trees.SampleTrees;
import io.github.abhikul4u.patterns.trees.model.Group;
import io.github.abhikul4u.patterns.trees.model.Terminal;
import io.github.abhikul4u.patterns.trees.walk.Trees;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FeesTest {

    @Test
    void feeForTheSmallTreeWorkedOutByHand() {
        // Terminals: T-1 499 + 0.18% of 1,00,000 = 679; T-2 499 + 90 = 589; T-3 499 + 360 = 859;
        // T-4 is inactive and settled nothing, so 0. Stores: three at 99 = 297. Total 2,424 rupees.
        assertThat(Fees.monthlyFee(SampleTrees.chain())).isEqualTo(2_424_00L);
    }

    @Test
    void roundingIsHalfUpOnPaise() {
        // 0.18% of 1,389 paise = 2.5002 paise, rounds to 3; of 1,375 paise = 2.475, rounds to 2.
        assertThat(Fees.monthlyFee(new Terminal("T", "T", 1_389, 1, false))).isEqualTo(3);
        assertThat(Fees.monthlyFee(new Terminal("T", "T", 1_375, 1, false))).isEqualTo(2);
    }

    @Test
    void anOverflowingFeeIsAnErrorInBothImplementations() {
        Terminal huge = new Terminal("T-1", "T", Long.MAX_VALUE / 18, 1, true);
        assertThatThrownBy(() -> Fees.monthlyFee(huge)).isInstanceOf(ArithmeticException.class);
        assertThatThrownBy(() -> huge.accept(new FeeVisitor())).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void theSwitchAndTheVisitorAgreeOnEveryGeneratedTree() {
        for (long seed = 1; seed <= 20; seed++) {
            Group tree = SampleTrees.generated(5, 8, 4, seed);
            assertThat(Fees.monthlyFee(tree)).isEqualTo(tree.accept(new FeeVisitor()));
        }
    }

    @Test
    void theRecursiveCompositeAndTheIterativeWalkAgree() {
        for (long seed = 1; seed <= 20; seed++) {
            Group tree = SampleTrees.generated(5, 8, 4, seed);
            assertThat(Trees.settledPaise(tree)).isEqualTo(tree.settledPaise());
        }
    }
}
