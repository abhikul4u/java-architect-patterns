package io.github.abhikul4u.patterns.sharing.scopes;

import io.github.abhikul4u.patterns.sharing.scopes.CheckoutServices.NaiveCheckout;
import io.github.abhikul4u.patterns.sharing.scopes.CheckoutServices.SafeCheckout;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

class ScopesTest {

    @Test
    void prototypeInjectedIntoSingletonLeaksStateBetweenRequests() {
        try (var context = new AnnotationConfigApplicationContext(CheckoutServices.class)) {
            NaiveCheckout checkout = context.getBean(NaiveCheckout.class);
            checkout.receipt("ORD-1", 49_900);
            String second = checkout.receipt("ORD-2", 19_900);
            // The bug: the second customer's receipt contains the first customer's order.
            assertThat(second).contains("ORD-1").contains("ORD-2");
        }
    }

    @Test
    void objectProviderGivesEachRequestItsOwnInstance() {
        try (var context = new AnnotationConfigApplicationContext(CheckoutServices.class)) {
            SafeCheckout checkout = context.getBean(SafeCheckout.class);
            checkout.receipt("ORD-1", 49_900);
            String second = checkout.receipt("ORD-2", 19_900);
            assertThat(second).doesNotContain("ORD-1").contains("ORD-2");
        }
    }

    @Test
    void springSingletonIsPerContainerNotPerJvm() {
        try (var one = new AnnotationConfigApplicationContext(CheckoutServices.class);
             var two = new AnnotationConfigApplicationContext(CheckoutServices.class)) {
            assertThat(one.getBean(SafeCheckout.class)).isSameAs(one.getBean(SafeCheckout.class));
            assertThat(one.getBean(SafeCheckout.class)).isNotSameAs(two.getBean(SafeCheckout.class));
        }
    }
}
