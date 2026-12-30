package io.github.abhikul4u.patterns.lookalikes.state.classic;

/**
 * The classic State pattern, for comparison with {@code Transitions}: the payment holds a state
 * object and forwards every request to it; each state class decides what the request means and
 * which state comes next. The behavior changes as the state changes, without an if-chain in
 * {@code PaymentContext}.
 */
public final class PaymentContext {

    private State state;

    public PaymentContext(long amountPaise) {
        if (amountPaise <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        this.state = new Created(amountPaise);
    }

    public void authorize(String authCode) { state = state.authorize(authCode); }

    public void decline(String reason) { state = state.decline(reason); }

    public void capture(long amountPaise) { state = state.capture(amountPaise); }

    public void cancel() { state = state.cancel(); }

    public void refund(long amountPaise) { state = state.refund(amountPaise); }

    public String stateName() { return state.name(); }

    public long capturedPaise() { return state.capturedPaise(); }

    public long refundedPaise() { return state.refundedPaise(); }

    /** Every request is refused unless a state overrides it: deny by default here too. */
    abstract static class State {
        State authorize(String authCode) { throw refused("AUTHORIZE"); }
        State decline(String reason) { throw refused("DECLINE"); }
        State capture(long amountPaise) { throw refused("CAPTURE"); }
        State cancel() { throw refused("CANCEL"); }
        State refund(long amountPaise) { throw refused("REFUND"); }
        long capturedPaise() { return 0; }
        long refundedPaise() { return 0; }
        abstract String name();

        private IllegalStateException refused(String event) {
            return new IllegalStateException(event + " is not allowed in state " + name());
        }
    }

    static final class Created extends State {
        private final long amountPaise;
        Created(long amountPaise) { this.amountPaise = amountPaise; }
        @Override State authorize(String authCode) { return new Authorized(amountPaise); }
        @Override State decline(String reason) { return new Failed(); }
        @Override String name() { return "CREATED"; }
    }

    static final class Authorized extends State {
        private final long amountPaise;
        Authorized(long amountPaise) { this.amountPaise = amountPaise; }
        @Override State capture(long amount) {
            if (amount <= 0 || amount > amountPaise) {
                return super.capture(amount);
            }
            return new Captured(amount, 0);
        }
        @Override State cancel() { return new Voided(); }
        @Override String name() { return "AUTHORIZED"; }
    }

    static final class Captured extends State {
        private final long captured;
        private final long refunded;
        Captured(long captured, long refunded) { this.captured = captured; this.refunded = refunded; }
        @Override State refund(long amount) {
            if (amount <= 0 || amount > captured - refunded) {
                return super.refund(amount);
            }
            long total = refunded + amount;
            return total == captured ? new Refunded(captured) : new Captured(captured, total);
        }
        @Override long capturedPaise() { return captured; }
        @Override long refundedPaise() { return refunded; }
        @Override String name() { return "CAPTURED"; }
    }

    static final class Refunded extends State {
        private final long captured;
        Refunded(long captured) { this.captured = captured; }
        @Override long capturedPaise() { return captured; }
        @Override long refundedPaise() { return captured; }
        @Override String name() { return "REFUNDED"; }
    }

    static final class Voided extends State {
        @Override String name() { return "VOIDED"; }
    }

    static final class Failed extends State {
        @Override String name() { return "FAILED"; }
    }
}
