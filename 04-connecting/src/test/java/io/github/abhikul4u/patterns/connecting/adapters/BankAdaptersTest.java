package io.github.abhikul4u.patterns.connecting.adapters;

import io.github.abhikul4u.patterns.connecting.adapters.bank.BankAGatewayAdapter;
import io.github.abhikul4u.patterns.connecting.adapters.bank.BankBGatewayAdapter;
import io.github.abhikul4u.patterns.connecting.core.PaymentGateway;
import io.github.abhikul4u.patterns.connecting.core.PaymentGateway.GatewayResult;
import io.github.abhikul4u.patterns.connecting.vendor.banka.BankAClient;
import io.github.abhikul4u.patterns.connecting.vendor.bankb.BankBApi;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class BankAdaptersTest {

    @Test
    void twoVeryDifferentBanksLookTheSameThroughThePort() {
        List<PaymentGateway> gateways = List.of(
                new BankAGatewayAdapter(new BankAClient()), new BankBGatewayAdapter(new BankBApi()));
        for (PaymentGateway gateway : gateways) {
            assertThat(gateway.charge("pay_1", 49_900)).isInstanceOf(GatewayResult.Approved.class);
            assertThat(gateway.charge("pay_2", 60_000_00)).isInstanceOf(GatewayResult.Declined.class);
        }
    }

    @Test
    void declineReasonsAreOursNotTheBanks() {
        var a = (GatewayResult.Declined) new BankAGatewayAdapter(new BankAClient()).charge("pay_1", 60_000_00);
        var b = (GatewayResult.Declined) new BankBGatewayAdapter(new BankBApi()).charge("pay_1", 60_000_00);
        assertThat(a.reason()).isEqualTo(PaymentGateway.DeclineReason.INSUFFICIENT_FUNDS);
        assertThat(b.reason()).isEqualTo(PaymentGateway.DeclineReason.LIMIT_EXCEEDED);
        assertThat(a.bankDetail()).startsWith("bank-a 51");           // kept for diagnostics only
    }

    @Test
    void outagesBecomeRetryableOutcomesNotVendorExceptions() {
        BankAClient a = new BankAClient();
        BankBApi b = new BankBApi();
        a.simulateOutage(true);
        b.simulateOutage(true);
        assertThat(new BankAGatewayAdapter(a).charge("pay_1", 100)).isInstanceOf(GatewayResult.Unavailable.class);
        assertThat(new BankBGatewayAdapter(b).charge("pay_1", 100)).isInstanceOf(GatewayResult.Unavailable.class);
    }

    @Test
    void adapterTranslatesPaiseIntoTheBanksRupeeTextExactly() {
        AtomicReference<Map<String, String>> sent = new AtomicReference<>();
        BankAClient spy = new BankAClient() {
            @Override
            public Map<String, String> submitTxn(Map<String, String> fields) {
                sent.set(fields);
                return super.submitTxn(fields);
            }
        };
        new BankAGatewayAdapter(spy).charge("pay_7", 49_905);
        assertThat(sent.get()).containsEntry("TXN_AMT", "499.05").containsEntry("CURRENCY", "356");
    }
}
