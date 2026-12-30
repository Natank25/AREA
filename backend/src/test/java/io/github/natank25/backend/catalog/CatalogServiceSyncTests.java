package io.github.natank25.backend.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.TestcontainersConfiguration;
import io.github.natank25.backend.connectors.ConnectorService;
import io.github.natank25.backend.connectors.timer.TimerService;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** Each test runs in a transaction that is rolled back, so the rows it adds do not reach the other tests. */
@SpringBootTest
@ActiveProfiles("api")
@Import(TestcontainersConfiguration.class)
@Transactional
class CatalogServiceSyncTests {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void addsTheRowOfANewConnector() {
        sync(service("sync_new"));

        assertThat(jdbc.queryForObject(
                        "SELECT disabled_at IS NULL FROM catalog.services WHERE key = 'sync_new'", Boolean.class))
                .isTrue();
    }

    @Test
    void keepsAServiceThatAnAdministratorDisabled() {
        Instant disabledAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        jdbc.update("UPDATE catalog.services SET disabled_at = ? WHERE key = 'timer'", Timestamp.from(disabledAt));

        sync(new TimerService());

        assertThat(jdbc.queryForObject("SELECT disabled_at FROM catalog.services WHERE key = 'timer'", Timestamp.class))
                .isEqualTo(Timestamp.from(disabledAt));
    }

    @Test
    void canRunAgain() {
        sync(service("sync_twice"));
        sync(service("sync_twice"));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM catalog.services WHERE key = 'sync_twice'", Long.class))
                .isOne();
    }

    private void sync(ConnectorService... services) {
        new CatalogServiceSync(List.of(services), jdbc).afterSingletonsInstantiated();
    }

    private static ConnectorService service(String key) {
        return new ConnectorService() {
            @Override
            public String key() {
                return key;
            }

            @Override
            public String name() {
                return key;
            }

            @Override
            public String description() {
                return "A service of the test.";
            }
        };
    }
}
