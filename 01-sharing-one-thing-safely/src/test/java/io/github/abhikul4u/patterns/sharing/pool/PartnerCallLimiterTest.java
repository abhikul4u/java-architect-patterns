package io.github.abhikul4u.patterns.sharing.pool;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class PartnerCallLimiterTest {

    @Test
    void thousandsOfVirtualThreadsButNeverMoreThanTheLimitInFlight() throws Exception {
        PartnerCallLimiter limiter = new PartnerCallLimiter(5);
        List<String> ids = IntStream.range(0, 2_000).mapToObj(i -> "pay-" + i).toList();

        List<String> statuses = limiter.callAll(ids, id -> {
            try {
                Thread.sleep(2); // simulated partner latency
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return id + ":SETTLED";
        });

        assertThat(statuses).hasSize(2_000).first().isEqualTo("pay-0:SETTLED");
        assertThat(limiter.peakInFlight()).isLessThanOrEqualTo(5);
    }
}
