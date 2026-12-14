package io.github.natank25.backend.notification;

import java.util.UUID;

/** The notification does not exist or belongs to another user. Both cases look the same to the caller. */
public class NotificationNotFoundException extends RuntimeException {

    public NotificationNotFoundException(UUID notificationId) {
        super("Notification " + notificationId + " not found");
    }
}
