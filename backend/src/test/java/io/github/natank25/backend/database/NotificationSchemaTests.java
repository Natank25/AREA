package io.github.natank25.backend.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.natank25.backend.notification.Notification;
import io.github.natank25.backend.notification.NotificationRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

class NotificationSchemaTests extends DatabaseTest {

    @Autowired
    private NotificationRepository notifications;

    private UUID userId;
    private UUID executionId;

    @BeforeEach
    void createExecution() {
        userId = insertUser("notified");
        UUID workflowId = insertWorkflow(userId);
        UUID versionId = insertVersion(workflowId, 1);
        insertNode(versionId, "trigger", "trigger", null);
        executionId = insertExecution(insertOccurrence(insertSubscription(workflowId), "event-1"), versionId);
        checkDeferredConstraints();
    }

    @Test
    void entityIsSavedAndReadBack() {
        UUID id = notifications
                .save(new Notification(userId, executionId, "notify", "Report sent", "Sent to the team"))
                .getId();
        reload();

        Notification read = notifications.findById(id).orElseThrow();
        read.markRead(Instant.parse("2026-12-11T10:00:00Z"));
        read.markRead(Instant.parse("2026-12-12T10:00:00Z"));
        reload();

        Notification stored = notifications.findById(id).orElseThrow();
        assertThat(stored.getTitle()).isEqualTo("Report sent");
        assertThat(stored.getBody()).isEqualTo("Sent to the team");
        assertThat(stored.getCreatedAt()).isNotNull();
        assertThat(stored.getReadAt()).isEqualTo(Instant.parse("2026-12-11T10:00:00Z"));
        assertThat(notifications.findByExecutionIdAndNodeKey(executionId, "notify"))
                .map(Notification::getId)
                .contains(id);
    }

    @Test
    void stepHasAtMostOneNotification() {
        insertNotification(executionId, "notify", "First");

        assertThatThrownBy(() -> insertNotification(executionId, "notify", "Second"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void notificationsWithoutAStepAreNotLimited() {
        insertNotification(null, null, "First");
        insertNotification(null, null, "Second");

        assertThat(count("SELECT count(*) FROM notification.notifications WHERE user_id = ?", userId))
                .isEqualTo(2);
    }

    @Test
    void deletingTheExecutionKeepsTheNotificationWithoutItsLink() {
        UUID id = insertNotification(executionId, "notify", "Report sent");
        setRole("area_app");

        jdbc.update("DELETE FROM execution.executions WHERE id = ?", executionId);

        assertThat(jdbc.queryForObject(
                        "SELECT execution_id FROM notification.notifications WHERE id = ?", UUID.class, id))
                .isNull();
    }

    @Test
    void emptyTitleIsRejected() {
        assertThatThrownBy(() -> insertNotification(executionId, "notify", ""))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void titleLongerThanTheLimitIsRejected() {
        insertNotification(null, null, "t".repeat(Notification.TITLE_MAX_LENGTH));

        assertThatThrownBy(() -> insertNotification(null, null, "t".repeat(Notification.TITLE_MAX_LENGTH + 1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void bodyLongerThanTheLimitIsRejected() {
        String insert = "INSERT INTO notification.notifications (user_id, title, body) VALUES (?, 'title', ?)";
        jdbc.update(insert, userId, "b".repeat(Notification.BODY_MAX_LENGTH));

        assertThatThrownBy(() -> jdbc.update(insert, userId, "b".repeat(Notification.BODY_MAX_LENGTH + 1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private UUID insertNotification(UUID executionId, String nodeKey, String title) {
        return jdbc.queryForObject("""
            INSERT INTO notification.notifications (user_id, execution_id, node_key, title)
            VALUES (?, ?, ?, ?) RETURNING id
            """, UUID.class, userId, executionId, nodeKey, title);
    }
}
