package io.github.natank25.backend.admin;

import io.github.natank25.backend.common.LocalizedException;
import io.github.natank25.backend.common.LocalizedMessage;
import java.util.UUID;

/** An administrative resource does not exist. */
public class AdminResourceNotFoundException extends LocalizedException {

    private AdminResourceNotFoundException(LocalizedMessage message) {
        super(message);
    }

    public static AdminResourceNotFoundException user(UUID userId) {
        return new AdminResourceNotFoundException(
                LocalizedMessage.of("error.admin.userNotFound", "User {0} not found", userId.toString()));
    }

    public static AdminResourceNotFoundException service(String serviceId) {
        return new AdminResourceNotFoundException(
                LocalizedMessage.of("error.admin.serviceNotFound", "Service {0} not found", serviceId));
    }
}
