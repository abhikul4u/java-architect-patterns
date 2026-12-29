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
            try (Connection connection = dataSources.pool(Workload.REPORTING).getConnection()) {
                assertThat(connection.isReadOnly()).isTrue();
            }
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
