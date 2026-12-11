package io.github.natank25.backend.connections;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceConnectionRepository extends JpaRepository<ServiceConnection, UUID> {

    List<ServiceConnection> findAllByUserIdOrderByServiceKeyAsc(UUID userId);

    Optional<ServiceConnection> findByUserIdAndServiceKey(UUID userId, String serviceKey);
}
