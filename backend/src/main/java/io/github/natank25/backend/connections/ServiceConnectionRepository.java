package io.github.natank25.backend.connections;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceConnectionRepository extends JpaRepository<ServiceConnection, UUID> {}
