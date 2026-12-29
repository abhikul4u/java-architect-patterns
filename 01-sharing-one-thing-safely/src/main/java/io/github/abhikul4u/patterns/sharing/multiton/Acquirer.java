package io.github.abhikul4u.patterns.sharing.multiton;

/**
 * The banks and networks the platform sends card and UPI-style payments to.
 *
 * <p>The keys of a Multiton must be a bounded set. An enum makes that a compile-time fact:
 * nobody can create a client for a key that does not exist, and the map can never grow
 * without limit.
 */
public enum Acquirer {
    BANK_A("https://acquirer-a.example/payments", 20),
    BANK_B("https://acquirer-b.example/payments", 10),
    NETWORK_C("https://network-c.example/v2/pay", 30);

    private final String endpoint;
    private final int maxConcurrentCalls;

    Acquirer(String endpoint, int maxConcurrentCalls) {
        this.endpoint = endpoint;
        this.maxConcurrentCalls = maxConcurrentCalls;
    }

    public String endpoint() {
        return endpoint;
    }

    /** Each partner agreed a different concurrency limit, so each needs its own client. */
    public int maxConcurrentCalls() {
        return maxConcurrentCalls;
    }
}
