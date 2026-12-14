package io.github.natank25.backend.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

class PersonalDataSchemaTests extends DatabaseTest {

    @Test
    void deletingAUserRemovesTheirDataAndKeepsTheAudit() {
        UUID userId = insertUser("leaving");
        jdbc.update("INSERT INTO connections.service_connections (user_id, service_key) VALUES (?, 'google')", userId);
        jdbc.update(
                "INSERT INTO auth.sessions (user_id, token_hash, expires_at) VALUES (?, 'h', now() + interval '1 day')",
                userId);
        UUID workflowId = insertWorkflow(userId);
        UUID versionId = insertVersion(workflowId, 1);
        insertNode(versionId, "trigger", "trigger", null);
        UUID occurrenceId = insertOccurrence(insertSubscription(workflowId), "event-1");
        UUID executionId = insertExecution(occurrenceId, versionId);
        jdbc.update("INSERT INTO execution.jobs (execution_id) VALUES (?)", executionId);
        jdbc.update(
                "INSERT INTO notification.notifications (user_id, execution_id, title) VALUES (?, ?, 'Sent')",
                userId,
                executionId);
        jdbc.update(
                "INSERT INTO admin.audit_events (actor_id, action, target_type) VALUES (?, 'user.disable', 'user')",
                userId);
        checkDeferredConstraints();
        setRole("area_app");

        jdbc.update("DELETE FROM auth.users WHERE id = ?", userId);

        assertThat(count("SELECT count(*) FROM auth.sessions WHERE user_id = ?", userId))
                .isZero();
        assertThat(count("SELECT count(*) FROM connections.service_connections WHERE user_id = ?", userId))
                .isZero();
        assertThat(count("SELECT count(*) FROM workflow.workflows WHERE id = ?", workflowId))
                .isZero();
        assertThat(count("SELECT count(*) FROM hooks.occurrences WHERE id = ?", occurrenceId))
                .isZero();
        assertThat(count("SELECT count(*) FROM execution.executions WHERE id = ?", executionId))
                .isZero();
        assertThat(count("SELECT count(*) FROM execution.jobs WHERE execution_id = ?", executionId))
                .isZero();
        assertThat(count("SELECT count(*) FROM notification.notifications WHERE user_id = ?", userId))
                .isZero();
        assertThat(count("SELECT count(*) FROM admin.audit_events WHERE actor_id = ?", userId))
                .isEqualTo(1);
    }

    @Test
    void auditEventsAreAppendOnlyForTheApplication() {
        setRole("area_app");
        jdbc.update("INSERT INTO admin.audit_events (action, target_type) VALUES ('service.disable', 'service')");

        assertThatThrownBy(() -> jdbc.update("DELETE FROM admin.audit_events"))
                .isInstanceOf(DataAccessException.class)
                .rootCause()
                .hasMessageContaining("permission denied");
    }

    @Test
    void noSecretIsStoredAsPlainText() {
        List<String> plainTextSecrets = jdbc.queryForList(
                """
                SELECT table_schema || '.' || table_name || '.' || column_name
                FROM information_schema.columns
                WHERE table_schema = ANY (?)
                  AND column_name ~ '(password|token|secret)'
                  AND column_name !~ '_hash$'
                  AND data_type IN ('text', 'character varying', 'character', 'jsonb', 'json')
                """, String.class, (Object) SchemaMigrationTests.MODULE_SCHEMAS.toArray(String[]::new));

        assertThat(plainTextSecrets).isEmpty();
    }
}
