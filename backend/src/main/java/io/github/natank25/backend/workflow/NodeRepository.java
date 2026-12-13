package io.github.natank25.backend.workflow;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NodeRepository extends JpaRepository<Node, NodeId> {

    List<Node> findByIdVersionId(UUID versionId);

    Optional<Node> findFirstByIdVersionIdAndKind(UUID versionId, NodeKind kind);
}
