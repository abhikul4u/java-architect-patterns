package io.github.abhikul4u.patterns.connecting.notify;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BridgeTest {

    private static final String ITEMS = "2 x Masala Chai 250g\n1 x Ginger Biscuits 300g\n3 x Elaichi Rusk 200g\n1 x Assam Gold Leaf Tea 500g\nDelivery: free (order above Rs. 499)";

    @Test
    void theSameMessageAdaptsToEachChannelsLimits() {
        Channel sms = Channels.sms();
        Channel email = Channels.email();
        new Message.Receipt(sms, "ORD-1", "Rs. 499.00", ITEMS).sendTo("98xxxxxx01");
        new Message.Receipt(email, "ORD-1", "Rs. 499.00", ITEMS).sendTo("asha@example.com");
        assertThat(sms.outbox().get(0)).contains("Full receipt in the app").doesNotContain("Masala");
        assertThat(email.outbox().get(0)).contains("Masala Chai");
    }

    @Test
    void anyMessageWorksOnAnyChannel() {
        for (Channel channel : new Channel[] {Channels.sms(), Channels.email(), Channels.whatsApp()}) {
            new Message.Otp(channel, "482913").sendTo("x");
            new Message.RefundAlert(channel, "ORD-9", "Rs. 120.00").sendTo("x");
            assertThat(channel.outbox()).hasSize(2);
        }
    }

    @Test
    void oneRupeeSignHalvesWhatAnSmsCanCarry() {
        String hundredChars = "x".repeat(100);
        assertThat(Channels.smsCapacityFor("Paid Rs. 499.00")).isEqualTo(160);
        assertThat(Channels.smsCapacityFor("Paid \u20b9499.00")).isEqualTo(70);
        assertThat(Channels.smsCapacityFor("It\u2019s done")).isEqualTo(70);   // a curly apostrophe too
        Channel sms = Channels.sms();
        sms.deliver("x", "Rs. " + hundredChars);
        assertThatThrownBy(() -> sms.deliver("x", "\u20b9 " + hundredChars)).hasMessageContaining("UCS-2");
    }
}
