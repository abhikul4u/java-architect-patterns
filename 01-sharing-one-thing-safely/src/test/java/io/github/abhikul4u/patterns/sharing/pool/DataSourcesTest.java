package io.github.abhikul4u.patterns.sharing.pool;

import io.github.abhikul4u.patterns.sharing.pool.DataSources.Workload;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DataSourcesTest {

    private static final String URL = "jdbc:h2:mem:payments;DB_CLOSE_DELAY=-1";

    @Test
    void eachWorkloadHasItsOwnNamedBoundedPool() throws SQLException {
        try (DataSources dataSources = new DataSources(URL, "sa", "")) {
            assertThat(dataSources.pool(Workload.PAYMENTS)).isNotSameAs(dataSources.pool(Workload.REPORTING));
            assertThat(dataSources.pool(Workload.PAYMENTS).getPoolName()).isEqualTo("db-payments");
            assertThat(dataSources.pool(Workload.REPORTING).getMaximumPoolSize()).isEqualTo(3);
            // The pool asks for read-only connections, but setReadOnly is only a hint to the driver.
            // H2 ignores it; the PostgreSQL driver turns it into a read-only transaction.
            // To guarantee it, connect the reporting pool with a database role that can only read.
            assertThat(dataSources.pool(Workload.REPORTING).isReadOnly()).isTrue();
            assertThat(dataSources.pool(Workload.PAYMENTS).isReadOnly()).isFalse();
        }
    }

    @Test
    void aBusyReportingPoolDoesNotStarvePayments() throws SQLException {
        try (DataSources dataSources = new DataSources(URL, "sa", "")) {
            var reporting = dataSources.pool(Workload.REPORTING);
            reporting.setConnectionTimeout(250);
            List<Connection> held = new ArrayList<>();
            try {
                for (int i = 0; i < 3; i++) {
                    held.add(reporting.getConnection()); // a heavy report takes every reporting connection
                }
                assertThatThrownBy(reporting::getConnection).isInstanceOf(SQLTransientConnectionException.class);
                try (Connection checkout = dataSources.pool(Workload.PAYMENTS).getConnection()) {
                    assertThat(checkout.isValid(1)).isTrue(); // checkout still gets a connection
                }
            } finally {
                for (Connection c : held) {
                    c.close();
                }
            }
        }
    }
}
