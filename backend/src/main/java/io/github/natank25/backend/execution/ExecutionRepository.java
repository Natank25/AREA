package io.github.natank25.backend.execution;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExecutionRepository extends JpaRepository<Execution, UUID> {

    /** The executions of a workflow owned by {@code ownerId}, newest first, up to {@code limit}. */
    @Query("""
        select e from Execution e, WorkflowVersion v, Workflow w
        where e.workflowVersionId = v.id and v.workflowId = w.id
          and w.id = :workflowId and w.ownerId = :ownerId
        order by e.createdAt desc
        """)
    List<Execution> findByWorkflowIdAndOwnerId(
            @Param("workflowId") UUID workflowId, @Param("ownerId") UUID ownerId, Limit limit);

    /** An execution, only if its workflow is owned by {@code ownerId}. */
    @Query("""
        select e from Execution e, WorkflowVersion v, Workflow w
        where e.workflowVersionId = v.id and v.workflowId = w.id
          and e.id = :executionId and w.ownerId = :ownerId
        """)
    Optional<Execution> findByIdAndOwnerId(@Param("executionId") UUID executionId, @Param("ownerId") UUID ownerId);
}
