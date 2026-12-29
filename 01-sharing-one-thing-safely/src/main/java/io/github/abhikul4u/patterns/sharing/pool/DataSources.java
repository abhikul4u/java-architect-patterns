package io.github.abhikul4u.patterns.sharing.pool;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Pools inside a Multiton: one HikariCP connection pool per database, never one per request.
 *
 * <p>Business need: live payment traffic and finance reporting share a database server.
 * A heavy report must never take the connections that checkout needs. So each workload gets
 * its own named, bounded pool, and the reporting pool is small and read-only.
 *
 * <p>Sizing: HikariCP's own guidance starts from {@code (core_count * 2) + effective_spindle_count}
 * of the <i>database</i> server, then tunes by measurement. Pools are usually far smaller than
 * people expect. Remember that the database sees the sum of every pool on every instance.
 */
public final class DataSources implements AutoCloseable {

    /** The workloads, each with its own pool. A bounded enum again: one pool per key. */
    public enum Workload {
        /** Checkout and payment writes: latency-sensitive. */
        PAYMENTS(10, 2_000, false),
        /** Finance and settlement reports: slow queries, read-only, kept small on purpose. */
        REPORTING(3, 10_000, true);

        final int maxPoolSize;
        final long connectionTimeoutMillis;
        final boolean readOnly;

        Workload(int maxPoolSize, long connectionTimeoutMillis, boolean readOnly) {
            this.maxPoolSize = maxPoolSize;
            this.connectionTimeoutMillis = connectionTimeoutMillis;
            this.readOnly = readOnly;
        }
    }

    private final Map<Workload, HikariDataSource> pools = new EnumMap<>(Workload.class);

    /**
     * Creates one pool per workload against the given JDBC URL.
     * In production each workload would usually have its own URL (primary versus read replica).
     */
    public DataSources(String jdbcUrl, String user, String password) {
        for (Workload workload : Workload.values()) {
            HikariConfig config = new HikariConfig();
            config.setJdbcUrl(jdbcUrl);
            config.setUsername(user);
            config.setPassword(password);
            // Locale.ROOT: with a Turkish default locale, "I".toLowerCase() is a dotless i.
            config.setPoolName("db-" + workload.name().toLowerCase(Locale.ROOT)); // shows up in metrics and thread dumps
            config.setMaximumPoolSize(workload.maxPoolSize);
            // minimumIdle is left unset on purpose: it then equals maximumPoolSize, a fixed-size pool,
            // which HikariCP recommends. A pool that shrinks when idle must open connections (TCP, TLS,
            // authentication) at the worst moment: the first minute of a sale.
            config.setConnectionTimeout(workload.connectionTimeoutMillis); // fail fast instead of hanging requests
            config.setReadOnly(workload.readOnly);
            config.setLeakDetectionThreshold(30_000); // logs a stack trace if a connection is held over 30 seconds
            config.setMaxLifetime(Duration.ofMinutes(30).toMillis()); // the default; keep it below any proxy or firewall limit
            pools.put(workload, new HikariDataSource(config));
        }
    }

    /** The one pool for this workload. */
    public HikariDataSource pool(Workload workload) {
        return pools.get(workload);
    }

    @Override
    public void close() {
        pools.values().forEach(HikariDataSource::close);
    }
}
