package io.github.abhikul4u.patterns.connecting.checkout;

import io.github.abhikul4u.patterns.connecting.adapters.bank.BankAGatewayAdapter;
import io.github.abhikul4u.patterns.connecting.adapters.memory.InMemoryPaymentRepository;
import io.github.abhikul4u.patterns.connecting.core.PaymentService;
import io.github.abhikul4u.patterns.connecting.notify.Channel;
import io.github.abhikul4u.patterns.connecting.notify.Channels;
import io.github.abhikul4u.patterns.connecting.vendor.banka.BankAClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CheckoutFacadeTest {

    private final Inventory inventory = new Inventory();
    private final BankAClient bank = new BankAClient();
    private final Channel sms = Channels.sms();
    private CheckoutFacade checkout;

    @BeforeEach
    void setUp() {
        inventory.stock("CHAI-250G", 5);
        checkout = new CheckoutFacade(inventory,
                new PaymentService(new BankAGatewayAdapter(bank), new InMemoryPaymentRepository()), sms);
    }

    @Test
    void oneCallReservesPaysAndSendsAReceipt() {
        var result = checkout.placeOrder("ORD-1", "CHAI-250G", 2, 180_00, "98xxxxxx01");
        assertThat(result.outcome()).isEqualTo(CheckoutFacade.Outcome.CONFIRMED);
        assertThat(inventory.available("CHAI-250G")).isEqualTo(3);
        assertThat(sms.outbox()).singleElement().asString().contains("ORD-1").contains("Rs. 360.00");
    }

    @Test
    void aFailedPaymentReleasesTheReservedStock() {
        bank.simulateOutage(true);
        var result = checkout.placeOrder("ORD-2", "CHAI-250G", 2, 180_00, "98xxxxxx01");
        assertThat(result.outcome()).isEqualTo(CheckoutFacade.Outcome.TRY_AGAIN_LATER);
        assertThat(inventory.available("CHAI-250G")).isEqualTo(5);
        assertThat(sms.outbox()).isEmpty();
    }

    @Test
    void callingAgainForAConfirmedOrderChangesNothing() {
        var first = checkout.placeOrder("ORD-4", "CHAI-250G", 2, 180_00, "98xxxxxx01");
        var again = checkout.placeOrder("ORD-4", "CHAI-250G", 2, 180_00, "98xxxxxx01");
        assertThat(again).isEqualTo(first);
        assertThat(inventory.available("CHAI-250G")).isEqualTo(3);      // reserved once, not twice
        assertThat(sms.outbox()).hasSize(1);                             // one receipt
    }

    @Test
    void aFailedReceiptNeverFailsAPaidOrder() {
        Channel broken = new Channel() {
            public String name() { return "broken"; }
            public int maxLength() { return 160; }
            public void deliver(String recipient, String text) { throw new IllegalStateException("SMS provider down"); }
            public java.util.List<String> outbox() { return java.util.List.of(); }
        };
        var facade = new CheckoutFacade(inventory,
                new PaymentService(new BankAGatewayAdapter(bank), new InMemoryPaymentRepository()), broken);
        var result = facade.placeOrder("ORD-5", "CHAI-250G", 1, 180_00, "98xxxxxx01");
        assertThat(result.outcome()).isEqualTo(CheckoutFacade.Outcome.CONFIRMED);
        assertThat(facade.receiptsToRetry()).containsExactly("ORD-5");
    }

    @Test
    void outOfStockNeverChargesTheCustomer() {
        var result = checkout.placeOrder("ORD-3", "CHAI-250G", 9, 180_00, "98xxxxxx01");
        assertThat(result.outcome()).isEqualTo(CheckoutFacade.Outcome.OUT_OF_STOCK);
        assertThat(result.paymentId()).isNull();
    }
}
