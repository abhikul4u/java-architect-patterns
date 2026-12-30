package io.github.abhikul4u.patterns.trees.ops;

/**
 * The monthly platform fee, shared by both implementations so they can't drift apart.
 * Illustrative numbers, in paise: ₹499 rental per active terminal, ₹99 per store, plus 18 basis
 * points of what each terminal settled, rounded half up (post 3 explains why the rounding rule
 * belongs in one named place).
 */
final class FeeRules {

    static final long ACTIVE_TERMINAL_RENTAL = 499_00;
    static final long STORE_FEE = 99_00;
    static final long BASIS_POINTS = 18;

    private FeeRules() {
    }

    static long onSettled(long settledPaise) {
        return Math.floorDiv(Math.addExact(Math.multiplyExact(settledPaise, BASIS_POINTS), 5_000), 10_000);
    }
}
