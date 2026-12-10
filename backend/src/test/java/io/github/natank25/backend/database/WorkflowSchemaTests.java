package io.github.natank25.backend.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;

class WorkflowSchemaTests extends DatabaseTest {

    private UUID workflowId;
    private UUID versionId;

    @BeforeEach
    void createVersion() {
        workflowId = insertWorkflow(insertUser("builder"));
        versionId = insertVersion(workflowId, 1);
    }

    @Test
    void versionWithTriggerAndFiveReactionsIsAccepted() {
        insertNode(versionId, "trigger", "trigger", "r1");
        for (int i = 1; i <= 5; i++) {
            insertNode(versionId, "r" + i, "reaction", i < 5 ? "r" + (i + 1) : null);
        }

        assertThatCode(this::checkDeferredConstraints).doesNotThrowAnyException();
        assertThat(count("SELECT count(*) FROM workflow.nodes WHERE version_id = ? AND kind = 'reaction'", versionId))
                .isEqualTo(5);
    }

    @Test
    void conditionWithEmptyBranchesIsAccepted() {
        insertNode(versionId, "trigger", "trigger", "check");
        insertNode(versionId, "check", "condition", null, null, null);

        assertThatCode(this::checkDeferredConstraints).doesNotThrowAnyException();
    }

    @Test
    void conditionWithOneBranchIsAccepted() {
        insertNode(versionId, "trigger", "trigger", "check");
        insertNode(versionId, "check", "condition", null, "notify", null);
        insertNode(versionId, "notify", "reaction", null);

        assertThatCode(this::checkDeferredConstraints).doesNotThrowAnyException();
    }

    @Test
    void secondTriggerIsRejected() {
        insertNode(versionId, "trigger", "trigger", null);

        assertThatThrownBy(() -> insertNode(versionId, "other", "trigger", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void secondConditionIsRejected() {
        insertNode(versionId, "trigger", "trigger", "first");
        insertNode(versionId, "first", "condition", null, "second", null);

        assertThatThrownBy(() -> insertNode(versionId, "second", "condition", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void versionWithoutTriggerIsRejectedAtCommit() {
        insertNode(versionId, "only", "reaction", null);

        assertThatThrownBy(this::checkDeferredConstraints)
                .isInstanceOf(DataAccessException.class)
                .rootCause()
                .hasMessageContaining("has no trigger node");
    }

    @Test
    void successorMustExistInTheSameVersion() {
        insertNode(versionId, "trigger", "trigger", "missing");

        assertThatThrownBy(this::checkDeferredConstraints).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void onlyAConditionHasBranches() {
        insertNode(versionId, "notify", "reaction", null);

        assertThatThrownBy(() -> insertNode(versionId, "trigger", "trigger", null, "notify", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void unknownNodeKindIsRejected() {
        assertThatThrownBy(() -> insertNode(versionId, "loop", "loop", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void nodeConfigMustBeAnObject() {
        assertThatThrownBy(() -> jdbc.update("""
            INSERT INTO workflow.nodes (version_id, node_key, kind, type_key, config)
            VALUES (?, 'trigger', 'trigger', 'timer.scheduled', '[]')
            """, versionId)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void currentVersionMustBelongToTheWorkflow() {
        insertNode(versionId, "trigger", "trigger", null);
        UUID otherWorkflowId = insertWorkflow(insertUser("other"));
        jdbc.update("UPDATE workflow.workflows SET current_version_id = ? WHERE id = ?", versionId, otherWorkflowId);

        assertThatThrownBy(this::checkDeferredConstraints).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void versionsAreImmutableForTheApplication() {
        insertNode(versionId, "trigger", "trigger", null);
        setRole("area_app");

        assertThatThrownBy(() ->
                        jdbc.update("UPDATE workflow.nodes SET type_key = 'changed' WHERE version_id = ?", versionId))
                .isInstanceOf(DataAccessException.class)
                .rootCause()
                .hasMessageContaining("permission denied");
    }

    @Test
    void deletingAWorkflowRemovesItsVersionsAndNodes() {
        insertNode(versionId, "trigger", "trigger", null);
        checkDeferredConstraints();
        setRole("area_app");

        jdbc.update("DELETE FROM workflow.workflows WHERE id = ?", workflowId);

        assertThat(count("SELECT count(*) FROM workflow.nodes WHERE version_id = ?", versionId))
                .isZero();
    }

    @Test
    void versionSettingsHaveDatabaseDefaults() {
        assertThat(jdbc.queryForMap("""
            SELECT step_timeout::text AS step_timeout, lease::text AS lease,
                   retry_backoff::text AS retry_backoff, max_attempts,
                   schedule_interval::text AS schedule_interval
            FROM workflow.workflow_versions WHERE id = ?
            """, versionId))
                .containsExactly(
                        Map.entry("step_timeout", "00:00:30"),
                        Map.entry("lease", "00:02:00"),
                        Map.entry("retry_backoff", "00:00:30"),
                        Map.entry("max_attempts", 3),
                        Map.entry("schedule_interval", "01:00:00"));
    }

    @Test
    void versionSettingsMustBePositive() {
        assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO workflow.workflow_versions (workflow_id, version, step_timeout) VALUES (?, 2, '0"
                                + " seconds')",
                        workflowId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void versionNeedsAtLeastOneAttempt() {
        assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO workflow.workflow_versions (workflow_id, version, max_attempts) VALUES (?, 2, 0)",
                        workflowId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
