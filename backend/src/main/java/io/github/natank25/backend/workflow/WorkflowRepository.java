package io.github.natank25.backend.workflow;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowRepository extends JpaRepository<Workflow, UUID> {

    Optional<Workflow> findByIdAndOwnerId(UUID id, UUID ownerId);

    List<Workflow> findAllByOwnerIdOrderByUpdatedAtDesc(UUID ownerId);
}
