package io.github.natank25.backend.database;

import io.github.natank25.backend.TestcontainersConfiguration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Base class for schema tests. Each test runs in a transaction that is rolled back, so a test may
 * end with a statement that fails and aborts the transaction.
 */
@SpringBootTest
@ActiveProfiles("api")
@Import(TestcontainersConfiguration.class)
@Transactional
abstract class DatabaseTest {

    @Autowired
    protected JdbcTemplate jdbc;

    /** Runs the rest of the test transaction as {@code role}. */
    protected void setRole(String role) {
        jdbc.execute("SET LOCAL ROLE " + role);
    }

    protected UUID insertUser(String username) {
        return jdbc.queryForObject(
                "INSERT INTO auth.users (username, password_hash) VALUES (?, 'hash') RETURNING id",
                UUID.class,
                username);
    }

    protected long count(String sql, Object... args) {
        Long count = jdbc.queryForObject(sql, Long.class, args);
        return count == null ? 0 : count;
    }
}
