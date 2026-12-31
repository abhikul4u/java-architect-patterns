package io.github.abhikul4u.patterns.telling.mediator;

import io.github.abhikul4u.patterns.telling.events.PaymentEvent.Method;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CheckoutFormTest {

    private static final List<Offer> OFFERS = List.of(
            new Offer("CARD10", Optional.of(Method.CARD), 10, 150_00, 1_000_00),
            new Offer("FEST5", Optional.empty(), 5, 100_00, 0));

    @Test
    void payStaysDisabledUntilAMethodIsChosen() {
        CheckoutForm form = new CheckoutForm(1_200_00, OFFERS);
        assertThat(form.pay().enabled()).isFalse();
        assertThat(form.pay().label()).isEqualTo("Choose a payment method");

        form.pay().press(); // a disabled button does nothing
        assertThat(form.submitted()).isEmpty();

        form.method().select(Method.UPI);
        assertThat(form.pay().enabled()).isTrue();
        assertThat(form.pay().label()).isEqualTo("Pay ₹1200.00 with UPI");
    }

    @Test
    void aCardOfferWithUpiIsRefusedUntilTheMethodChanges() {
        CheckoutForm form = new CheckoutForm(1_200_00, OFFERS);
        form.method().select(Method.UPI);
        form.offer().enter(" card10 ");

        assertThat(form.offer().valid()).isFalse();
        assertThat(form.offer().message()).isEqualTo("Works only with CARD");
        assertThat(form.pay().enabled()).isFalse();
        assertThat(form.pay().label()).isEqualTo("Fix or remove the offer code");

        form.method().select(Method.CARD); // one change in one part updates two others

        assertThat(form.offer().valid()).isTrue();
        assertThat(form.offer().message()).isEqualTo("You save ₹120.00");
        assertThat(form.pay().label()).isEqualTo("Pay ₹1080.00 with CARD");
    }

    @Test
    void offersRespectTheirCapAndMinimumOrder() {
        CheckoutForm big = new CheckoutForm(5_000_00, OFFERS);
        big.method().select(Method.CARD);
        big.offer().enter("CARD10");
        assertThat(big.offer().message()).isEqualTo("You save ₹150.00"); // 10% would be ₹500

        CheckoutForm small = new CheckoutForm(800_00, OFFERS);
        small.method().select(Method.CARD);
        small.offer().enter("CARD10");
        assertThat(small.offer().message()).isEqualTo("Needs an order of at least ₹1000.00");

        small.offer().enter("NOPE");
        assertThat(small.offer().message()).isEqualTo("This code is not valid");
        small.offer().enter("");
        assertThat(small.offer().valid()).isTrue();
        assertThat(small.pay().enabled()).isTrue();
    }

    @Test
    void saveCardIsOfferedOnlyForCardsAndNeverKeptByAccident() {
        CheckoutForm form = new CheckoutForm(1_200_00, OFFERS);
        assertThat(form.saveCard().visible()).isFalse();
        assertThatThrownBy(() -> form.saveCard().tick(true)).isInstanceOf(IllegalStateException.class);

        form.method().select(Method.CARD);
        assertThat(form.saveCard().visible()).isTrue();
        assertThat(form.saveCard().ticked()).isFalse(); // consent is never pre-ticked
        form.saveCard().tick(true);

        form.method().select(Method.UPI);
        form.method().select(Method.CARD);
        assertThat(form.saveCard().ticked()).isFalse(); // switching away cleared it
    }

    @Test
    void pressingPayHandsOverWhatTheFormShows() {
        CheckoutForm form = new CheckoutForm(1_200_00, OFFERS);
        form.method().select(Method.CARD);
        form.offer().enter("FEST5");
        form.saveCard().tick(true);

        form.pay().press();

        assertThat(form.submitted()).contains(
                new CheckoutRequest(1_200_00, 60_00, 1_140_00, Method.CARD, "FEST5", true));
    }
}
