package io.github.abhikul4u.patterns.lookalikes.strategy;

/** Basis-point arithmetic in one place: checked, and rounded half up to the paisa. */
final class BasisPoints {

    static final int MAX = 1_000;   // 10 percent: anything higher is a configuration mistake

    private BasisPoints() {
    }

    static long of(long amountPaise, int basisPoints) {
        return Math.floorDiv(Math.addExact(Math.multiplyExact(amountPaise, basisPoints), 5_000), 10_000);
    }

    static void check(int basisPoints, String where) {
        if (basisPoints < 0 || basisPoints > MAX) {
            throw new IllegalArgumentException(where + ": basis points must be 0 to " + MAX + ", was " + basisPoints);
        }
    }
}
