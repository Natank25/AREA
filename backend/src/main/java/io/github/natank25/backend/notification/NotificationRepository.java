package io.github.natank25.backend.notification;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Optional<Notification> findByExecutionIdAndNodeKey(UUID executionId, String nodeKey);
}
