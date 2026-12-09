package io.github.natank25.backend.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class ExecutionSchemaTests extends DatabaseTest {

    private UUID versionId;
    private UUID subscriptionId;

    @BeforeEach
    void createWorkflow() {
        UUID workflowId = insertWorkflow(insertUser("runner"));
        versionId = insertVersion(workflowId, 1);
        insertNode(versionId, "trigger", "trigger", null);
        subscriptionId = insertSubscription(workflowId);
    }

    @Test
    void repeatedDeliveryOfAnOccurrenceIsRejected() {
        insertOccurrence(subscriptionId, "event-1");

        assertThatThrownBy(() -> insertOccurrence(subscriptionId, "event-1"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void repeatedDeliveryCreatesNoExecutionWithOnConflictDoNothing() {
        String recordOccurrence = """
            INSERT INTO hooks.occurrences (subscription_id, external_event_id) VALUES (?, 'event-1')
            ON CONFLICT (subscription_id, external_event_id) DO NOTHING RETURNING id
            """;
        List<UUID> first = jdbc.queryForList(recordOccurrence, UUID.class, subscriptionId);
        List<UUID> second = jdbc.queryForList(recordOccurrence, UUID.class, subscriptionId);

        assertThat(first).hasSize(1);
        assertThat(second).isEmpty();
    }

    @Test
    void sameEventIdFromAnotherSubscriptionIsAccepted() {
        UUID otherWorkflowId = insertWorkflow(insertUser("other"));
        UUID otherSubscriptionId = insertSubscription(otherWorkflowId);
        insertOccurrence(subscriptionId, "event-1");

        insertOccurrence(otherSubscriptionId, "event-1");

        assertThat(count("SELECT count(*) FROM hooks.occurrences WHERE external_event_id = 'event-1'"))
                .isEqualTo(2);
    }

    @Test
    void occurrenceHasAtMostOneExecution() {
        UUID occurrenceId = insertOccurrence(subscriptionId, "event-1");
        insertExecution(occurrenceId, versionId);

        assertThatThrownBy(() -> insertExecution(occurrenceId, versionId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void executionHasAtMostOneJob() {
        UUID executionId = insertExecution(insertOccurrence(subscriptionId, "event-1"), versionId);
        String enqueue = "INSERT INTO execution.jobs (execution_id) VALUES (?)";
        jdbc.update(enqueue, executionId);

        assertThatThrownBy(() -> jdbc.update(enqueue, executionId)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unknownExecutionStatusIsRejected() {
        UUID executionId = insertExecution(insertOccurrence(subscriptionId, "event-1"), versionId);

        assertThatThrownBy(() ->
                        jdbc.update("UPDATE execution.executions SET status = 'paused' WHERE id = ?", executionId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void stepRecordsTheConditionResult() {
        UUID executionId = insertExecution(insertOccurrence(subscriptionId, "event-1"), versionId);
        jdbc.update("""
            INSERT INTO execution.execution_steps (execution_id, node_key, status, condition_result)
            VALUES (?, 'check', 'succeeded', false)
            """, executionId);

        assertThat(jdbc.queryForObject(
                        "SELECT condition_result FROM execution.execution_steps WHERE execution_id = ?",
                        Boolean.class,
                        executionId))
                .isFalse();
    }

    @Test
    void appRoleCanRecordAnOccurrenceAndQueueItsExecution() {
        setRole("area_app");

        UUID executionId = insertExecution(insertOccurrence(subscriptionId, "event-1"), versionId);
        jdbc.update("INSERT INTO execution.jobs (execution_id) VALUES (?)", executionId);

        assertThat(count(
                        "SELECT count(*) FROM execution.jobs WHERE status = 'pending' AND execution_id = ?",
                        executionId))
                .isEqualTo(1);
    }
}
