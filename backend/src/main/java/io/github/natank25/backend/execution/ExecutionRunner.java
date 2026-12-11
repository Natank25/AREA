package io.github.natank25.backend.execution;

import io.github.natank25.backend.connectors.ConditionRunner;
import io.github.natank25.backend.connectors.ReactionRunner;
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
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

/**
 * Runs one claimed job: walks the nodes of the execution's version from the trigger, following the
 * condition's branch, and records each step.
 *
 * <ul>
 *   <li>A node without a successor ends the path, and the execution succeeds (D8).
 *   <li>Each step is saved in its own transaction, so the history shows progress during the run.
 *   <li>Every write is made only while the worker holds the job: the check and the write commit
 *       together (see {@link JobQueue#whileHolding}). A worker that lost the job, or whose copy of
 *       the execution is older than another writer's change (its {@code version}), stops without
 *       writing.
 *   <li>Each step runs with the step timeout of the workflow settings. While it runs, the lease is
 *       extended every third of the lease, so a step may run longer than the lease without another
 *       worker taking the job over. If the job was taken over anyway, the step is cancelled and its
 *       result is not recorded.
 *   <li>A step whose outcome is unknown is run again only when that is safe: always for a trigger or
 *       a condition, and for a reaction that is {@linkplain ReactionRunner#idempotent() idempotent}.
 *       Otherwise the execution fails, since running the reaction again could repeat its effect.
 *       The outcome is unknown when the step times out (the cancelled call may still complete), and
 *       when the next attempt finds the step still running: its worker crashed, stopped, or lost the
 *       job during the step.
 *   <li>A retryable failure puts the job back in the queue while attempts remain. A retry reuses the
 *       steps that already succeeded instead of running them again.
 *   <li>Any other failure, or the last attempt, ends the execution as failed with the step's error.
 *   <li>Once {@link #stop()} is called, no new step starts, and a step that fails is left as it is:
 *       the step stays running, the execution is not changed and the job keeps its lease, so it is
 *       taken again once the lease expires. A failure caused by the worker stopping says nothing
 *       about the workflow; whether the step may run again is decided as above.
 * </ul>
 */
@Service
public class ExecutionRunner {

    private static final Logger LOG = LoggerFactory.getLogger(ExecutionRunner.class);

    /** Why a step whose outcome is unknown is not run again. */
    private static final String NOT_RERUN = "not retried: the reaction may still have run";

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

    /**
     * Stops the runner: steps in progress are interrupted and no new step starts. The runs that were
     * in progress stop without recording a failure.
     */
    @PreDestroy
    public void stop() {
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
        Map<String, Node> graph = graphOf(execution);
        try {
            if (job.attempt() > job.settings().maxAttempts()) {
                holding(job, () -> {
                    markInterruptedSteps(execution.getId(), graph);
                    return failNow(
                            job, execution, "Gave up after " + job.settings().maxAttempts() + " attempts");
                });
                return;
            }
            holding(job, () -> start(job, execution, graph)).ifPresent(started -> walk(job, started, graph));
        } catch (LeaseLostException e) {
            LOG.warn("Stopping job {} of worker {}: {}", job.jobId(), job.workerId(), e.getMessage());
        }
    }

    /**
     * Marks the steps left running by an earlier attempt as failed, then the execution as running.
     * Called while holding the job.
     *
     * @return the saved execution, or empty when a step left running is a reaction that is not safe
     *     to run again: the execution is then failed
     */
    private Optional<Execution> start(ClaimedJob job, Execution execution, Map<String, Node> graph) {
        Optional<String> unsafe = markInterruptedSteps(execution.getId(), graph);
        if (unsafe.isPresent()) {
            failNow(job, execution, unsafe.get() + ": " + NOT_RERUN);
            return Optional.empty();
        }
        execution.setStatus(ExecutionStatus.RUNNING);
        if (execution.getStartedAt() == null) {
            execution.setStartedAt(Instant.now());
        }
        return Optional.of(executions.save(execution));
    }

    /**
     * Runs {@code write} in one transaction, only while this worker holds the job, and extends the
     * lease.
     *
     * @throws LeaseLostException with nothing written, when another worker took the job over or
     *     another writer changed the execution since it was read
     */
    private <T> T holding(ClaimedJob job, Supplier<T> write) {
        try {
            return queue.whileHolding(job, write)
                    .orElseThrow(() -> new LeaseLostException("another worker took the job over"));
        } catch (OptimisticLockingFailureException e) {
            throw new LeaseLostException("another writer changed the execution");
        }
    }

    /** Everything a run needs, loaded once before the walk. */
    private record RunState(
            ClaimedJob job,
            Execution execution,
            UUID ownerId,
            Map<String, Object> payload,
            Map<String, Node> graph,
            Map<String, ExecutionStep> succeeded,
            Map<String, Map<String, Object>> outputs) {

        /** The node the walk starts from, or null when the version has none. */
        Node trigger() {
            return graph.values().stream()
                    .filter(node -> node.getKind() == NodeKind.TRIGGER)
                    .findFirst()
                    .orElse(null);
        }
    }

    /** What happened at a node: the walk goes on (with the condition result, if any) or stops. */
    private record StepOutcome(boolean stop, Boolean branch) {

        static final StepOutcome STOP = new StepOutcome(true, null);

        static StepOutcome next(Boolean branch) {
            return new StepOutcome(false, branch);
        }
    }

    /** Follows the path from the trigger until a node has no successor, then marks the run as succeeded. */
    private void walk(ClaimedJob job, Execution execution, Map<String, Node> graph) {
        RunState run = loadRun(job, execution, graph);
        Node current = run.trigger();
        int visited = 0;
        while (current != null) {
            if (stepExecutor.isShutdown()) {
                LOG.info("Worker stopping, leaving execution {} to a later attempt", execution.getId());
                return;
            }
            if (++visited > run.graph().size()) {
                String error = keyOf(current) + ": the path loops";
                holding(job, () -> failNow(job, execution, error));
                return;
            }
            StepOutcome outcome = visit(run, current);
            if (outcome.stop()) {
                return;
            }
            current = run.graph().get(successor(current, outcome.branch()));
        }
        succeed(job, execution);
    }

    private RunState loadRun(ClaimedJob job, Execution execution, Map<String, Node> graph) {
        Map<String, ExecutionStep> succeeded = succeededSteps(execution.getId());
        Map<String, Map<String, Object>> outputs = new HashMap<>();
        succeeded.forEach((key, step) -> outputs.put(key, step.getOutput() == null ? Map.of() : step.getOutput()));
        return new RunState(job, execution, ownerOf(execution), payloadOf(execution), graph, succeeded, outputs);
    }

    /** The data of the occurrence that started the run: the trigger's output. */
    private Map<String, Object> payloadOf(Execution execution) {
        return occurrences
                .findById(execution.getOccurrenceId())
                .map(occurrence -> occurrence.getPayload())
                .orElse(Map.of());
    }

    /** The nodes of the version the run is pinned to, by node key. */
    private Map<String, Node> graphOf(Execution execution) {
        return nodes.findByIdVersionId(execution.getWorkflowVersionId()).stream()
                .collect(Collectors.toMap(ExecutionRunner::keyOf, Function.identity()));
    }

    /** Steps that succeeded in earlier attempts, by node key. A retry reuses them instead of running them again. */
    private Map<String, ExecutionStep> succeededSteps(UUID executionId) {
        return steps.findByExecutionIdAndStatus(executionId, StepStatus.SUCCEEDED).stream()
                .collect(Collectors.toMap(ExecutionStep::getNodeKey, Function.identity(), (a, b) -> a));
    }

    /** Reuses the result of a node that succeeded in an earlier attempt, or runs it now. */
    private StepOutcome visit(RunState run, Node node) {
        ExecutionStep previous = run.succeeded().get(keyOf(node));
        if (previous != null) {
            return StepOutcome.next(previous.getConditionResult());
        }
        return execute(run, node);
    }

    /**
     * Runs a node as a new step of this attempt. Stops the walk when the step fails: the failure is
     * recorded and the job retried or failed.
     *
     * @throws LeaseLostException when the worker no longer holds the job
     */
    private StepOutcome execute(RunState run, Node node) {
        String key = keyOf(node);
        ExecutionStep step = holding(
                run.job(),
                () -> steps.save(new ExecutionStep(
                        run.execution().getId(), key, run.job().attempt())));
        try {
            return StepOutcome.next(runStep(run, node, step));
        } catch (LeaseLostException e) {
            throw e;
        } catch (StepException | RuntimeException e) {
            if (stepExecutor.isShutdown()) {
                LOG.info(
                        "Worker stopping, leaving step {} of execution {} to a later attempt",
                        key,
                        run.execution().getId());
                return StepOutcome.STOP;
            }
            return recordStepFailure(run, key, step, e);
        }
    }

    /** Records why a step failed, then retries the job or fails the execution. */
    private StepOutcome recordStepFailure(RunState run, String key, ExecutionStep step, Exception error) {
        if (error instanceof StepException e) {
            holding(run.job(), () -> {
                recordFailure(step, e.getMessage());
                return handleFailure(run.job(), run.execution(), key, e);
            });
            return StepOutcome.STOP;
        }
        LOG.warn(
                "Step {} of execution {} failed unexpectedly",
                key,
                run.execution().getId(),
                error);
        holding(run.job(), () -> {
            recordFailure(step, "Unexpected error: " + error.getMessage());
            return failNow(run.job(), run.execution(), key + ": unexpected error");
        });
        return StepOutcome.STOP;
    }

    /** Runs one node and records its result. Returns the condition result, or null for other nodes. */
    private Boolean runStep(RunState run, Node node, ExecutionStep step) throws StepException {
        if (node.getKind() == NodeKind.TRIGGER) {
            recordSuccess(run, step, run.payload());
            return null;
        }
        StepContext context = prepareContext(run, node, step);
        if (node.getKind() == NodeKind.CONDITION) {
            boolean branch = evaluateCondition(run, node, context);
            step.setConditionResult(branch);
            recordSuccess(run, step, Map.of("result", branch));
            return branch;
        }
        recordSuccess(run, step, runReaction(run, node, context));
        return null;
    }

    /** Fills the node's references from earlier outputs and records the result as the step's input. */
    private StepContext prepareContext(RunState run, Node node, ExecutionStep step) throws StepException {
        Map<String, Object> config = ReferenceResolver.resolve(node.getConfig(), run.outputs());
        step.setInput(config);
        return new StepContext(run.execution().getId(), run.ownerId(), keyOf(node), config);
    }

    private boolean evaluateCondition(RunState run, Node node, StepContext context) throws StepException {
        ConditionRunner condition = runners.condition(node.getTypeKey());
        return withTimeout(run.job(), safeToRunAgain(node), () -> condition.evaluate(context));
    }

    private Map<String, Object> runReaction(RunState run, Node node, StepContext context) throws StepException {
        ReactionRunner reaction = runners.reaction(node.getTypeKey());
        Map<String, Object> result = withTimeout(run.job(), safeToRunAgain(node), () -> reaction.run(context));
        return result == null ? Map.of() : result;
    }

    /**
     * Saves the step as succeeded, which also extends the lease, and makes its output available to
     * the next steps.
     *
     * @throws LeaseLostException when the worker no longer holds the job; nothing is saved
     */
    private void recordSuccess(RunState run, ExecutionStep step, Map<String, Object> output) {
        step.setStatus(StepStatus.SUCCEEDED);
        step.setOutput(output);
        step.setFinishedAt(Instant.now());
        holding(run.job(), () -> steps.save(step));
        run.outputs().put(step.getNodeKey(), output);
    }

    private void succeed(ClaimedJob job, Execution execution) {
        holding(job, () -> {
            execution.setStatus(ExecutionStatus.SUCCEEDED);
            execution.setError(null);
            execution.setFinishedAt(Instant.now());
            executions.save(execution);
            return queue.complete(job);
        });
    }

    private static String keyOf(Node node) {
        return node.getId().getNodeKey();
    }

    /**
     * Runs a step within the step timeout, extending the job's lease every third of the lease while
     * it runs.
     *
     * @param retryOnTimeout whether a timeout may be retried: false when the cancelled call could
     *     still complete and its effect would be repeated (see {@link #safeToRunAgain})
     *
     * @throws LeaseLostException when another worker took the job over; the step is cancelled
     */
    private <T> T withTimeout(ClaimedJob job, boolean retryOnTimeout, Callable<T> call) throws StepException {
        Duration timeout = job.settings().stepTimeout();
        long beatMillis = Math.max(1, job.settings().lease().toMillis() / 3);
        long deadline = System.nanoTime() + timeout.toNanos();
        Future<T> future = stepExecutor.submit(call);
        try {
            for (long left; (left = millisUntil(deadline)) > 0; ) {
                try {
                    return future.get(Math.min(left, beatMillis), TimeUnit.MILLISECONDS);
                } catch (TimeoutException e) {
                    if (millisUntil(deadline) > 0 && !queue.heartbeat(job)) {
                        future.cancel(true);
                        throw new LeaseLostException("another worker took the job over during a step");
                    }
                }
            }
            future.cancel(true);
            if (!retryOnTimeout) {
                throw StepException.permanent("Timed out after " + timeout + " (" + NOT_RERUN + ")");
            }
            throw new StepException("Timed out after " + timeout, true);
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

    private static long millisUntil(long deadlineNanos) {
        return TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime());
    }

    private static String successor(Node node, Boolean branch) {
        if (node.getKind() == NodeKind.CONDITION) {
            return Boolean.TRUE.equals(branch) ? node.getTrueNodeKey() : node.getFalseNodeKey();
        }
        return node.getNextNodeKey();
    }

    /** Retries the job or fails the execution. Called while holding the job. */
    private boolean handleFailure(ClaimedJob job, Execution execution, String key, StepException e) {
        if (e.isRetryable() && job.attempt() < job.settings().maxAttempts()) {
            LOG.info("Step {} of execution {} failed, retrying: {}", key, execution.getId(), e.getMessage());
            return queue.retryLater(job);
        }
        return failNow(job, execution, key + ": " + e.getMessage());
    }

    /** Ends the execution as failed and the job with it. Called while holding the job. */
    private boolean failNow(ClaimedJob job, Execution execution, String error) {
        execution.setStatus(ExecutionStatus.FAILED);
        execution.setError(error);
        execution.setFinishedAt(Instant.now());
        executions.save(execution);
        return queue.fail(job);
    }

    private void recordFailure(ExecutionStep step, String error) {
        step.setStatus(StepStatus.FAILED);
        step.setError(error);
        step.setFinishedAt(Instant.now());
        steps.save(step);
    }

    /**
     * Steps left running by a worker that crashed, stopped or lost the job are marked as failed
     * before the retry. Called while holding the job.
     *
     * @return the key of one of those steps that is not {@linkplain #safeToRunAgain safe to run
     *     again}, if any
     */
    private Optional<String> markInterruptedSteps(UUID executionId, Map<String, Node> graph) {
        Optional<String> unsafe = Optional.empty();
        for (ExecutionStep step : steps.findByExecutionIdAndStatus(executionId, StepStatus.RUNNING)) {
            recordFailure(step, "Interrupted: the worker stopped");
            Node node = graph.get(step.getNodeKey());
            if (unsafe.isEmpty() && node != null && !safeToRunAgain(node)) {
                unsafe = Optional.of(step.getNodeKey());
            }
        }
        return unsafe;
    }

    /**
     * Whether running a node again after an unknown outcome cannot repeat an effect: true for a
     * trigger, a condition and an idempotent reaction. A reaction of an unknown type is never run,
     * so running it again is safe too.
     */
    private boolean safeToRunAgain(Node node) {
        if (node.getKind() != NodeKind.REACTION) {
            return true;
        }
        try {
            return runners.reaction(node.getTypeKey()).idempotent();
        } catch (StepException e) {
            return true;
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

    /**
     * The worker no longer holds the job: another worker took it over, or the execution changed. The
     * run stops without writing; {@link #run} logs why.
     */
    private static final class LeaseLostException extends RuntimeException {

        LeaseLostException(String reason) {
            super(reason, null, false, false);
        }
    }
}
