package io.github.natank25.backend.connections;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceConnectionRepository extends JpaRepository<ServiceConnection, UUID> {

    List<ServiceConnection> findAllByUserIdOrderByServiceKeyAsc(UUID userId);
}
