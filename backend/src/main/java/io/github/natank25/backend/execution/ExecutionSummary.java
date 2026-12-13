package io.github.natank25.backend.execution;

import java.time.Instant;
import java.util.UUID;

/** One run of a workflow, as listed in its history. */
public record ExecutionSummary(
        UUID id,
        UUID workflowId,
        UUID workflowVersionId,
        ExecutionStatus status,
        String error,
        Instant createdAt,
        Instant startedAt,
        Instant finishedAt) {

    static ExecutionSummary of(Execution execution, UUID workflowId) {
        return new ExecutionSummary(
                execution.getId(),
                workflowId,
                execution.getWorkflowVersionId(),
                execution.getStatus(),
                execution.getError(),
                execution.getCreatedAt(),
                execution.getStartedAt(),
                execution.getFinishedAt());
    }
}
