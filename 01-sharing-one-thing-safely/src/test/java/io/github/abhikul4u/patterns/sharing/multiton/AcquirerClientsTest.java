package io.github.abhikul4u.patterns.sharing.multiton;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

class AcquirerClientsTest {

    @Test
    void sameKeySameInstanceDifferentKeyDifferentInstance() {
        AcquirerClients clients = AcquirerClients.eager();
        assertThat(clients.forAcquirer(Acquirer.BANK_A)).isSameAs(clients.forAcquirer(Acquirer.BANK_A));
        assertThat(clients.forAcquirer(Acquirer.BANK_A)).isNotSameAs(clients.forAcquirer(Acquirer.BANK_B));
        assertThat(clients.size()).isEqualTo(Acquirer.values().length);
    }

    @Test
    void lazyMultitonCreatesOneClientPerKeyEvenUnderRace() throws Exception {
        AcquirerClients clients = AcquirerClients.lazy();
        Set<AcquirerClient> seen = ConcurrentHashMap.newKeySet();
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(16)) {
            for (int i = 0; i < 64; i++) {
                pool.submit(() -> {
                    start.await();
                    seen.add(clients.forAcquirer(Acquirer.NETWORK_C));
                    return null;
                });
            }
            start.countDown();
        }
        assertThat(seen).hasSize(1);
        assertThat(clients.size()).isEqualTo(1); // only the key that was used exists
    }

    @Test
    void clientsShareStatePerKey() throws Exception {
        AcquirerClients clients = AcquirerClients.eager();
        clients.forAcquirer(Acquirer.BANK_A).authorize("p1", 10_000, 100);
        clients.forAcquirer(Acquirer.BANK_A).authorize("p2", 20_000, 100);
        assertThat(clients.forAcquirer(Acquirer.BANK_A).callCount()).isEqualTo(2);
        assertThat(clients.forAcquirer(Acquirer.BANK_B).callCount()).isZero();
    }
}
