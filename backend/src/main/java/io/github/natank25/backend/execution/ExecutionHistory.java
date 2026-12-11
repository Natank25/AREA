package io.github.natank25.backend.execution;

import io.github.natank25.backend.workflow.WorkflowNotFoundException;
import io.github.natank25.backend.workflow.WorkflowRepository;
import io.github.natank25.backend.workflow.WorkflowVersionRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the runs of a user's workflows, for {@code GET /workflows/{workflowId}/executions} and
 * {@code GET /executions/{executionId}}. Another user's workflow or execution is reported as not found.
 */
@Service
@Transactional(readOnly = true)
public class ExecutionHistory {

    /** Most runs a workflow's list returns, newest first; 0 lists them all. */
    static final int MAX_LISTED_EXECUTIONS = 0;

    private final ExecutionRepository executions;
    private final ExecutionStepRepository steps;
    private final WorkflowRepository workflows;
    private final WorkflowVersionRepository versions;

    public ExecutionHistory(
            ExecutionRepository executions,
            ExecutionStepRepository steps,
            WorkflowRepository workflows,
            WorkflowVersionRepository versions) {
        this.executions = executions;
        this.steps = steps;
        this.workflows = workflows;
        this.versions = versions;
    }

    /**
     * Lists the runs of a workflow, newest first, at most {@link #MAX_LISTED_EXECUTIONS} of them.
     *
     * @throws WorkflowNotFoundException when the workflow does not exist or belongs to another user
     */
    public List<ExecutionSummary> listForWorkflow(UUID ownerId, UUID workflowId) {
        workflows.findByIdAndOwnerId(workflowId, ownerId).orElseThrow(() -> new WorkflowNotFoundException(workflowId));
        Limit limit = MAX_LISTED_EXECUTIONS > 0 ? Limit.of(MAX_LISTED_EXECUTIONS) : Limit.unlimited();
        return executions.findByWorkflowIdAndOwnerId(workflowId, ownerId, limit).stream()
                .map(execution -> ExecutionSummary.of(execution, workflowId))
                .toList();
    }

    /**
     * Reads a run, its status and its steps.
     *
     * @throws ExecutionNotFoundException when the run does not exist or belongs to another user
     */
    public ExecutionDetail get(UUID ownerId, UUID executionId) {
        Execution execution = executions
                .findByIdAndOwnerId(executionId, ownerId)
                .orElseThrow(() -> new ExecutionNotFoundException(executionId));
        UUID workflowId = versions.findById(execution.getWorkflowVersionId())
                .orElseThrow(() -> new ExecutionNotFoundException(executionId))
                .getWorkflowId();
        List<ExecutionDetail.Step> recorded = steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId).stream()
                .map(ExecutionDetail.Step::of)
                .toList();
        return new ExecutionDetail(ExecutionSummary.of(execution, workflowId), recorded);
    }
}
