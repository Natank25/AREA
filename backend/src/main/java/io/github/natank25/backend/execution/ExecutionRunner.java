package io.github.natank25.backend.execution;

import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import io.github.natank25.backend.hooks.OccurrenceRepository;
import io.github.natank25.backend.workflow.Node;
import io.github.natank25.backend.workflow.NodeKind;
import io.github.natank25.backend.workflow.NodeRepository;
import io.github.natank25.backend.workflow.WorkflowRepository;
import io.github.natank25.backend.workflow.WorkflowVersionRepository;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Runs one claimed job: walks the nodes of the execution's version from the trigger, following the
 * condition's branch, and records each step.
 *
 * <ul>
 *   <li>A node without a successor ends the path, and the execution succeeds (D8).
 *   <li>Each step is saved in its own transaction, so the history shows progress during the run.
 *   <li>Each step runs with the step timeout of the workflow settings.
 *   <li>A retryable failure puts the job back in the queue while attempts remain. A retry reuses the
 *       steps that already succeeded instead of running them again.
 *   <li>Any other failure, or the last attempt, ends the execution as failed with the step's error.
 * </ul>
 */
@Service
public class ExecutionRunner {

    private static final Logger LOG = LoggerFactory.getLogger(ExecutionRunner.class);

    private final JobQueue queue;
    private final ExecutionRepository executions;
    private final ExecutionStepRepository steps;
    private final OccurrenceRepository occurrences;
    private final WorkflowVersionRepository versions;
    private final WorkflowRepository workflows;
    private final NodeRepository nodes;
    private final RunnerRegistry runners;
    private final ExecutorService stepExecutor = Executors.newVirtualThreadPerTaskExecutor();

    public ExecutionRunner(
            JobQueue queue,
            ExecutionRepository executions,
            ExecutionStepRepository steps,
            OccurrenceRepository occurrences,
            WorkflowVersionRepository versions,
            WorkflowRepository workflows,
            NodeRepository nodes,
            RunnerRegistry runners) {
        this.queue = queue;
        this.executions = executions;
        this.steps = steps;
        this.occurrences = occurrences;
        this.versions = versions;
        this.workflows = workflows;
        this.nodes = nodes;
        this.runners = runners;
    }

    @PreDestroy
    void shutdown() {
        stepExecutor.shutdownNow();
    }

    public void run(ClaimedJob job) {
        Execution execution = executions.findById(job.executionId()).orElse(null);
        if (execution == null) {
            LOG.info("Execution {} no longer exists, dropping job {}", job.executionId(), job.jobId());
            return;
        }
        if (isFinished(execution)) {
            finishJob(job, execution);
            return;
        }
        if (job.attempt() > job.settings().maxAttempts()) {
            fail(job, execution, "Gave up after " + job.settings().maxAttempts() + " attempts");
            return;
        }
        markInterruptedSteps(execution.getId());
        execution.setStatus(ExecutionStatus.RUNNING);
        if (execution.getStartedAt() == null) {
            execution.setStartedAt(Instant.now());
        }
        execution = executions.save(execution);
        walk(job, execution);
    }

    private void walk(ClaimedJob job, Execution execution) {
        UUID ownerId = ownerOf(execution);
        Map<String, Object> payload = occurrences
                .findById(execution.getOccurrenceId())
                .map(occurrence -> occurrence.getPayload())
                .orElse(Map.of());
        Map<String, Node> graph = nodes.findByIdVersionId(execution.getWorkflowVersionId()).stream()
                .collect(Collectors.toMap(node -> node.getId().getNodeKey(), Function.identity()));
        Map<String, ExecutionStep> done =
                steps.findByExecutionIdAndStatus(execution.getId(), StepStatus.SUCCEEDED).stream()
                        .collect(Collectors.toMap(ExecutionStep::getNodeKey, Function.identity(), (a, b) -> a));
        Map<String, Map<String, Object>> outputs = new HashMap<>();
        done.forEach((key, step) -> outputs.put(key, step.getOutput() == null ? Map.of() : step.getOutput()));

        Node current = graph.values().stream()
                .filter(node -> node.getKind() == NodeKind.TRIGGER)
                .findFirst()
                .orElse(null);
        int visited = 0;
        while (current != null) {
            String key = current.getId().getNodeKey();
            if (++visited > graph.size()) {
                fail(job, execution, key + ": the path loops");
                return;
            }
            Boolean branch;
            ExecutionStep previous = done.get(key);
            if (previous != null) {
                branch = previous.getConditionResult();
            } else {
                ExecutionStep step = steps.save(new ExecutionStep(execution.getId(), key, job.attempt()));
                try {
                    branch = runStep(job, execution, ownerId, current, payload, outputs, step);
                } catch (StepException e) {
                    recordFailure(step, e.getMessage());
                    handleFailure(job, execution, key, e);
                    return;
                } catch (RuntimeException e) {
                    LOG.warn("Step {} of execution {} failed unexpectedly", key, execution.getId(), e);
                    recordFailure(step, "Unexpected error: " + e.getMessage());
                    fail(job, execution, key + ": unexpected error");
                    return;
                }
                if (!queue.heartbeat(job)) {
                    LOG.warn("Worker {} lost job {}, stopping", job.workerId(), job.jobId());
                    return;
                }
            }
            current = graph.get(successor(current, branch));
        }
        execution.setStatus(ExecutionStatus.SUCCEEDED);
        execution.setError(null);
        execution.setFinishedAt(Instant.now());
        executions.save(execution);
        queue.complete(job);
    }

    /** Runs one node and records its result. Returns the condition result, or null for other nodes. */
    private Boolean runStep(
            ClaimedJob job,
            Execution execution,
            UUID ownerId,
            Node node,
            Map<String, Object> payload,
            Map<String, Map<String, Object>> outputs,
            ExecutionStep step)
            throws StepException {
        String key = node.getId().getNodeKey();
        Map<String, Object> output;
        Boolean branch = null;
        if (node.getKind() == NodeKind.TRIGGER) {
            output = payload;
        } else {
            Map<String, Object> config = ReferenceResolver.resolve(node.getConfig(), outputs);
            step.setInput(config);
            StepContext context = new StepContext(execution.getId(), ownerId, key, config);
            Duration timeout = job.settings().stepTimeout();
            if (node.getKind() == NodeKind.CONDITION) {
                var condition = runners.condition(node.getTypeKey());
                branch = withTimeout(timeout, () -> condition.evaluate(context));
                step.setConditionResult(branch);
                output = Map.of("result", branch);
            } else {
                var reaction = runners.reaction(node.getTypeKey());
                Map<String, Object> result = withTimeout(timeout, () -> reaction.run(context));
                output = result == null ? Map.of() : result;
            }
        }
        step.setStatus(StepStatus.SUCCEEDED);
        step.setOutput(output);
        step.setFinishedAt(Instant.now());
        steps.save(step);
        outputs.put(key, output);
        return branch;
    }

    private <T> T withTimeout(Duration timeout, Callable<T> call) throws StepException {
        Future<T> future = stepExecutor.submit(call);
        try {
            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw StepException.retryable("Timed out after " + timeout, e);
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw StepException.retryable("Interrupted", e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof StepException stepException) {
                throw stepException;
            }
            throw new StepException(String.valueOf(e.getCause().getMessage()), false, e.getCause());
        }
    }

    private static String successor(Node node, Boolean branch) {
        if (node.getKind() == NodeKind.CONDITION) {
            return Boolean.TRUE.equals(branch) ? node.getTrueNodeKey() : node.getFalseNodeKey();
        }
        return node.getNextNodeKey();
    }

    private void handleFailure(ClaimedJob job, Execution execution, String key, StepException e) {
        if (e.isRetryable() && job.attempt() < job.settings().maxAttempts()) {
            LOG.info("Step {} of execution {} failed, retrying: {}", key, execution.getId(), e.getMessage());
            queue.retryLater(job);
            return;
        }
        fail(job, execution, key + ": " + e.getMessage());
    }

    private void fail(ClaimedJob job, Execution execution, String error) {
        execution.setStatus(ExecutionStatus.FAILED);
        execution.setError(error);
        execution.setFinishedAt(Instant.now());
        executions.save(execution);
        queue.fail(job);
    }

    private void recordFailure(ExecutionStep step, String error) {
        step.setStatus(StepStatus.FAILED);
        step.setError(error);
        step.setFinishedAt(Instant.now());
        steps.save(step);
    }

    /** Steps left running by a worker that stopped are marked as failed before the retry. */
    private void markInterruptedSteps(UUID executionId) {
        for (ExecutionStep step : steps.findByExecutionIdAndStatus(executionId, StepStatus.RUNNING)) {
            recordFailure(step, "Interrupted: the worker stopped");
        }
    }

    private UUID ownerOf(Execution execution) {
        return versions.findById(execution.getWorkflowVersionId())
                .flatMap(version -> workflows.findById(version.getWorkflowId()))
                .map(workflow -> workflow.getOwnerId())
                .orElseThrow();
    }

    private static boolean isFinished(Execution execution) {
        return execution.getStatus() == ExecutionStatus.SUCCEEDED
                || execution.getStatus() == ExecutionStatus.FAILED
                || execution.getStatus() == ExecutionStatus.CANCELLED;
    }

    /** The execution ended but its job was not released, because the worker stopped in between. */
    private void finishJob(ClaimedJob job, Execution execution) {
        if (execution.getStatus() == ExecutionStatus.SUCCEEDED) {
            queue.complete(job);
        } else {
            queue.fail(job);
        }
    }
}
