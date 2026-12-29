package io.github.abhikul4u.patterns.sharing.scopes;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

/**
 * Dependency injection scopes, and the trap that catches most teams.
 *
 * <p>A Spring "singleton" is one instance per bean definition per container, not one per JVM
 * like the classic pattern. Most beans should be singletons, and they are safe to share only if
 * they hold no per-request state.
 *
 * <p>The trap: injecting a prototype into a singleton. Spring resolves the dependency once, when
 * it creates the singleton, so the singleton keeps one prototype instance for ever, and every
 * request shares it. {@link NaiveCheckout} shows the bug; {@link SafeCheckout} fixes it with
 * {@link ObjectProvider}, which asks the container for a fresh instance on each call.
 */
@Configuration
public class CheckoutServices {

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    public ReceiptBuilder receiptBuilder() {
        return new ReceiptBuilder();
    }

    /** Looks right, is wrong: this singleton receives one ReceiptBuilder and reuses it for every checkout. */
    @Bean
    public NaiveCheckout naiveCheckout(ReceiptBuilder receiptBuilder) {
        return new NaiveCheckout(receiptBuilder);
    }

    /** Correct: the singleton holds a provider and asks for a new ReceiptBuilder per checkout. */
    @Bean
    public SafeCheckout safeCheckout(ObjectProvider<ReceiptBuilder> receiptBuilders) {
        return new SafeCheckout(receiptBuilders);
    }

    public static final class NaiveCheckout {
        private final ReceiptBuilder builder;

        NaiveCheckout(ReceiptBuilder builder) {
            this.builder = builder;
        }

        public String receipt(String orderId, long amountPaise) {
            return builder.add("Order " + orderId).add("Amount " + amountPaise + " paise").build();
        }
    }

    public static final class SafeCheckout {
        private final ObjectProvider<ReceiptBuilder> builders;

        SafeCheckout(ObjectProvider<ReceiptBuilder> builders) {
            this.builders = builders;
        }

        public String receipt(String orderId, long amountPaise) {
            ReceiptBuilder builder = builders.getObject(); // new prototype instance every time
            return builder.add("Order " + orderId).add("Amount " + amountPaise + " paise").build();
        }
    }
}
