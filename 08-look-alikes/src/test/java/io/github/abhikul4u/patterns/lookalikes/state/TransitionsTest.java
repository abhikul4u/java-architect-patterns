package io.github.abhikul4u.patterns.lookalikes.state;

import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Authorize;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Cancel;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Capture;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Decline;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentEvent.Refund;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Authorized;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Captured;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Created;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Failed;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Refunded;
import io.github.abhikul4u.patterns.lookalikes.state.PaymentState.Voided;
import io.github.abhikul4u.patterns.lookalikes.state.classic.PaymentContext;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TransitionsTest {

    private static PaymentState run(PaymentState s, PaymentEvent... events) {
        for (PaymentEvent e : events) {
            s = Transitions.apply(s, e);
        }
        return s;
    }

    @Test
    void theHappyPathAndAPartialCapture() {
        assertThat(run(new Created(1_000_00), new Authorize("A1"), new Capture(1_000_00))).isEqualTo(new Captured(1_000_00, 0));
        assertThat(run(new Created(1_000_00), new Authorize("A1"), new Capture(600_00))).isEqualTo(new Captured(600_00, 0));
    }

    @Test
    void refundsAddUpAndTheLastOneEndsThePayment() {
        PaymentState s = run(new Created(1_000_00), new Authorize("A1"), new Capture(1_000_00), new Refund(300_00));
        assertThat(s).isEqualTo(new Captured(1_000_00, 300_00));
        assertThat(run(s, new Refund(700_00))).isEqualTo(new Refunded(1_000_00));
        assertThat(Transitions.isFinal(run(s, new Refund(700_00)))).isTrue();
    }

    @Test
    void theRulesInsideAStateAreEnforced() {
        PaymentState captured = new Captured(1_000_00, 300_00);
        assertThatThrownBy(() -> Transitions.apply(captured, new Refund(700_01)))
                .isInstanceOf(IllegalTransitionException.class).hasMessage("REFUND is not allowed in state CAPTURED");
        assertThatThrownBy(() -> Transitions.apply(new Authorized(500_00, "A1"), new Capture(500_01)))
                .isInstanceOf(IllegalTransitionException.class);
        assertThatThrownBy(() -> Transitions.apply(captured, new Refund(0))).isInstanceOf(IllegalTransitionException.class);
    }

    @Test
    void anythingNotListedIsRefused() {
        assertThatThrownBy(() -> Transitions.apply(new Created(100), new Capture(100))).isInstanceOf(IllegalTransitionException.class);
        assertThatThrownBy(() -> Transitions.apply(new Captured(100, 0), new Cancel())).isInstanceOf(IllegalTransitionException.class);
        assertThatThrownBy(() -> Transitions.apply(new Voided(100), new Capture(100))).isInstanceOf(IllegalTransitionException.class);
        assertThatThrownBy(() -> Transitions.apply(new Failed("x"), new Authorize("A"))).isInstanceOf(IllegalTransitionException.class);
        assertThatThrownBy(() -> Transitions.apply(new Refunded(100), new Refund(1))).isInstanceOf(IllegalTransitionException.class);
        assertThatThrownBy(() -> Transitions.apply(new Authorized(100, "A"), new Decline("late"))).isInstanceOf(IllegalTransitionException.class);
    }

    @Test
    void statesAndEventsCantHoldImpossibleData() {
        assertThatThrownBy(() -> new Captured(100, 100)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Captured(100, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Authorized(100, " ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Authorize("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Decline(null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theClassicStatePatternAndTheSwitchAgreeOnRandomEventSequences() {
        Random random = new Random(8);
        for (int run = 0; run < 2_000; run++) {
            long amount = 1 + random.nextInt(10_000);
            PaymentState s = new Created(amount);
            PaymentContext classic = new PaymentContext(amount);
            for (int step = 0; step < 6; step++) {
                PaymentEvent e = randomEvent(random, amount);
                boolean switchRefused = false;
                boolean classicRefused = false;
                try {
                    s = Transitions.apply(s, e);
                } catch (IllegalTransitionException x) {
                    switchRefused = true;
                }
                try {
                    send(classic, e);
                } catch (IllegalStateException x) {
                    classicRefused = true;
                }
                assertThat(classicRefused).as("run %d step %d %s", run, step, e).isEqualTo(switchRefused);
                assertThat(classic.stateName()).isEqualTo(s.name());
            }
        }
    }

    private static PaymentEvent randomEvent(Random random, long amount) {
        long some = random.nextLong(-1, amount + 2);
        return List.<PaymentEvent>of(new Authorize("A"), new Decline("no"), new Capture(some), new Cancel(), new Refund(some))
                .get(random.nextInt(5));
    }

    private static void send(PaymentContext c, PaymentEvent e) {
        switch (e) {
            case Authorize a -> c.authorize(a.authCode());
            case Decline d -> c.decline(d.reason());
            case Capture cap -> c.capture(cap.amountPaise());
            case Cancel x -> c.cancel();
            case Refund r -> c.refund(r.amountPaise());
        }
    }
}
