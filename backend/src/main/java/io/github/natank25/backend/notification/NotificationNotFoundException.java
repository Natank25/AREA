package io.github.natank25.backend.notification;

import io.github.natank25.backend.common.LocalizedException;
import io.github.natank25.backend.common.LocalizedMessage;
import java.util.UUID;

/** The notification does not exist or belongs to another user. Both cases look the same to the caller. */
public class NotificationNotFoundException extends LocalizedException {

    public NotificationNotFoundException(UUID notificationId) {
        super(LocalizedMessage.of(
                "error.notification.notFound", "Notification {0} not found", notificationId.toString()));
    }
}
