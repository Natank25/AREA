package io.github.natank25.backend.notification;

import java.time.Instant;
import java.util.UUID;

/**
 * A notification as the user reads it.
 *
 * @param executionId the run that sent it, {@code null} when that run was deleted
 * @param readAt when the user read it, {@code null} while it is unread
 */
public record NotificationView(
        UUID id, UUID executionId, String title, String body, Instant createdAt, Instant readAt) {

    static NotificationView of(Notification notification) {
        return new NotificationView(
                notification.getId(),
                notification.getExecutionId(),
                notification.getTitle(),
                notification.getBody(),
                notification.getCreatedAt(),
                notification.getReadAt());
    }
}
