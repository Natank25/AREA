package io.github.natank25.backend.database;

import io.github.natank25.backend.TestcontainersConfiguration;
import jakarta.persistence.EntityManager;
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

    @Autowired
    protected EntityManager entityManager;

    /** Writes pending JPA changes and empties the persistence context, so reads come from the database. */
    protected void reload() {
        entityManager.flush();
        entityManager.clear();
    }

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

    protected UUID insertWorkflow(UUID ownerId) {
        return jdbc.queryForObject(
                "INSERT INTO workflow.workflows (owner_id, name) VALUES (?, 'test') RETURNING id", UUID.class, ownerId);
    }

    protected UUID insertVersion(UUID workflowId, int version) {
        return jdbc.queryForObject(
                "INSERT INTO workflow.workflow_versions (workflow_id, version) VALUES (?, ?) RETURNING id",
                UUID.class,
                workflowId,
                version);
    }

    protected void insertNode(UUID versionId, String key, String kind, String next) {
        insertNode(versionId, key, kind, next, null, null);
    }

    protected void insertNode(UUID versionId, String key, String kind, String next, String whenTrue, String whenFalse) {
        jdbc.update("""
            INSERT INTO workflow.nodes
                (version_id, node_key, kind, type_key, next_node_key, true_node_key, false_node_key)
            VALUES (?, ?, ?, 'test.type', ?, ?, ?)
            """, versionId, key, kind, next, whenTrue, whenFalse);
    }

    protected UUID insertSubscription(UUID workflowId) {
        return jdbc.queryForObject("""
            INSERT INTO hooks.subscriptions (workflow_id, trigger_type, mode)
            VALUES (?, 'area.manual', 'manual') RETURNING id
            """, UUID.class, workflowId);
    }

    protected UUID insertOccurrence(UUID subscriptionId, String externalEventId) {
        return jdbc.queryForObject(
                "INSERT INTO hooks.occurrences (subscription_id, external_event_id) VALUES (?, ?) RETURNING id",
                UUID.class,
                subscriptionId,
                externalEventId);
    }

    protected UUID insertExecution(UUID occurrenceId, UUID versionId) {
        return jdbc.queryForObject(
                "INSERT INTO execution.executions (occurrence_id, workflow_version_id) VALUES (?, ?) RETURNING id",
                UUID.class,
                occurrenceId,
                versionId);
    }

    /** Runs the checks that would otherwise wait for the commit, such as deferred foreign keys. */
    protected void checkDeferredConstraints() {
        jdbc.execute("SET CONSTRAINTS ALL IMMEDIATE");
    }

    protected long count(String sql, Object... args) {
        Long count = jdbc.queryForObject(sql, Long.class, args);
        return count == null ? 0 : count;
    }
}
