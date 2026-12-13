package io.github.natank25.backend.execution;

import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.condition;
import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.reaction;
import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.trigger;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.area.ContainsCondition;
import io.github.natank25.backend.hooks.OccurrenceIntake;
import io.github.natank25.backend.hooks.SubscriptionMode;
import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import io.github.natank25.backend.testsupport.FakeRunners;
import io.github.natank25.backend.workflow.WorkflowSettings;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.context.annotation.Import;

@Import(FakeRunners.class)
class ExecutionRunnerTests extends EngineIntegrationTest {

    private static final Map<String, Object> URGENT_MAIL =
            Map.of("subject", "URGENT: server down", "from", "ops@example.com");

    @Autowired
    private OccurrenceIntake intake;

    @Autowired
    private JobQueue queue;

    @Autowired
    private ExecutionRunner runner;

    @Autowired
    private ExecutionRepository executions;

    @Autowired
    private ExecutionStepRepository steps;

    @Autowired
    private JobRepository jobs;

    @Autowired
    private AutowireCapableBeanFactory beanFactory;

    @BeforeEach
    void resetRunners() {
        FakeRunners.reset();
    }

    /** The urgent-mail workflow of docs/product/product-scope.md: four reactions when urgent, one otherwise. */
    private TestWorkflow urgentMailWorkflow() {
        return workflow(
                user(),
                SubscriptionMode.MANUAL,
                WorkflowSettings.DEFAULTS,
                trigger("area.manual", "check"),
                condition(
                        "check",
                        ContainsCondition.TYPE_KEY,
                        Map.of("value", "{{ trigger.subject }}", "contains", "urgent"),
                        "issue",
                        "ack_only"),
                reaction("issue", "test.echo", Map.of("title", "{{ trigger.subject }}", "number", 42), "notify"),
                reaction("notify", "test.echo", Map.of("text", "Issue #{{ issue.number }} opened"), "ack"),
                reaction("ack", "test.echo", Map.of("to", "{{ trigger.from }}"), "calendar"),
                reaction("calendar", "test.echo", Map.of("title", "Follow up {{ issue.title }}"), null),
                reaction("ack_only", "test.echo", Map.of("to", "{{ trigger.from }}"), null));
    }

    private Execution runOnce(TestWorkflow workflow, Map<String, Object> payload) {
        UUID executionId = intake.accept(
                        workflow.subscriptionId(), UUID.randomUUID().toString(), payload)
                .orElseThrow();
        runner.run(queue.claim("worker-test").orElseThrow());
        return executions.findById(executionId).orElseThrow();
    }

    private List<ExecutionStep> stepsOf(Execution execution) {
        return steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(execution.getId());
    }

    @Test
    void urgentMailRunsTheFourReactionsOfTheTrueBranch() {
        Execution execution = runOnce(urgentMailWorkflow(), URGENT_MAIL);

        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.SUCCEEDED);
        assertThat(execution.getStartedAt()).isNotNull();
        assertThat(execution.getFinishedAt()).isNotNull();
        List<ExecutionStep> recorded = stepsOf(execution);
        assertThat(recorded)
                .extracting(ExecutionStep::getNodeKey)
                .containsExactly("trigger", "check", "issue", "notify", "ack", "calendar");
        assertThat(recorded).allMatch(step -> step.getStatus() == StepStatus.SUCCEEDED);
        assertThat(recorded.get(0).getOutput()).isEqualTo(URGENT_MAIL);
        assertThat(recorded.get(1).getConditionResult()).isTrue();
        assertThat(recorded.get(3).getInput()).containsEntry("text", "Issue #42 opened");
        assertThat(recorded.get(5).getInput()).containsEntry("title", "Follow up URGENT: server down");
        assertThat(jobs.findByExecutionId(execution.getId()).orElseThrow().getStatus())
                .isEqualTo(JobStatus.DONE);
    }

    @Test
    void otherMailRunsOnlyTheFalseBranch() {
        Execution execution = runOnce(urgentMailWorkflow(), Map.of("subject", "Lunch?", "from", "bob@example.com"));

        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.SUCCEEDED);
        List<ExecutionStep> recorded = stepsOf(execution);
        assertThat(recorded).extracting(ExecutionStep::getNodeKey).containsExactly("trigger", "check", "ack_only");
        assertThat(recorded.get(1).getConditionResult()).isFalse();
        assertThat(recorded.get(2).getOutput()).containsEntry("to", "bob@example.com");
    }

    @Test
    void emptyBranchEndsTheExecutionAsSucceeded() {
        TestWorkflow workflow = workflow(
                user(),
                trigger("area.manual", "check"),
                condition(
                        "check",
                        ContainsCondition.TYPE_KEY,
                        Map.of("value", "{{ trigger.subject }}", "contains", "urgent"),
                        null,
                        null));

        Execution execution = runOnce(workflow, Map.of("subject", "urgent"));

        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.SUCCEEDED);
        assertThat(stepsOf(execution))
                .extracting(ExecutionStep::getConditionResult)
                .containsExactly(null, true);
    }

    @Test
    void failingReactionFailsTheExecutionWithItsError() {
        TestWorkflow workflow = workflow(
                user(),
                trigger("area.manual", "first"),
                reaction("first", "test.fail", Map.of(), "second"),
                reaction("second", "test.echo", Map.of(), null));

        Execution execution = runOnce(workflow, Map.of());

        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.FAILED);
        assertThat(execution.getError()).isEqualTo("first: Service refused the request");
        assertThat(stepsOf(execution))
                .extracting(ExecutionStep::getNodeKey, ExecutionStep::getStatus, ExecutionStep::getError)
                .containsExactly(
                        tuple("trigger", StepStatus.SUCCEEDED, null),
                        tuple("first", StepStatus.FAILED, "Service refused the request"));
        assertThat(jobs.findByExecutionId(execution.getId()).orElseThrow().getStatus())
                .isEqualTo(JobStatus.FAILED);
    }

    @Test
    void missingReferenceFailsWithoutRetry() {
        TestWorkflow workflow = workflow(
                user(),
                trigger("area.manual", "send"),
                reaction("send", "test.echo", Map.of("to", "{{ trigger.from }}"), null));

        Execution execution = runOnce(workflow, Map.of());

        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.FAILED);
        assertThat(execution.getError()).isEqualTo("send: No value for {{ trigger.from }}");
        assertThat(FakeRunners.CALLS).isEmpty();
    }

    @Test
    void unknownReactionTypeFailsTheExecution() {
        TestWorkflow workflow =
                workflow(user(), trigger("area.manual", "send"), reaction("send", "test.nope", Map.of(), null));

        Execution execution = runOnce(workflow, Map.of());

        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.FAILED);
        assertThat(execution.getError()).isEqualTo("send: Unknown reaction type test.nope");
    }

    @Test
    void slowReactionTimesOutWithTheWorkflowStepTimeout() {
        TestWorkflow workflow = workflow(
                user(),
                SubscriptionMode.MANUAL,
                new WorkflowSettings(Duration.ofMillis(200), null, null, 1),
                trigger("area.manual", "slow"),
                reaction("slow", "test.slow", Map.of("millis", 5000), null));

        Instant start = Instant.now();
        Execution execution = runOnce(workflow, Map.of());

        assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofSeconds(4));
        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.FAILED);
        assertThat(execution.getError())
                .isEqualTo("slow: Timed out after PT0.2S (not retried: the reaction may still have run)");
    }

    @Test
    void timedOutReactionIsNotRetriedUnlessIdempotent() {
        TestWorkflow workflow = workflow(
                user(),
                SubscriptionMode.MANUAL,
                new WorkflowSettings(Duration.ofMillis(200), null, Duration.ofMillis(1), 3),
                trigger("area.manual", "slow"),
                reaction("slow", "test.slow", Map.of("millis", 5000), null));

        Execution execution = runOnce(workflow, Map.of());

        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.FAILED);
        assertThat(jobs.findByExecutionId(execution.getId()).orElseThrow().getStatus())
                .isEqualTo(JobStatus.FAILED);
        assertThat(FakeRunners.CALLS).hasSize(1);
    }

    @Test
    void timedOutIdempotentReactionIsRetried() {
        TestWorkflow workflow = workflow(
                user(),
                SubscriptionMode.MANUAL,
                new WorkflowSettings(Duration.ofMillis(200), null, Duration.ofMillis(1), 3),
                trigger("area.manual", "slow"),
                reaction("slow", "test.slow.idempotent", Map.of("millis", 5000), null));

        Execution execution = runOnce(workflow, Map.of());

        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.RUNNING);
        assertThat(jobs.findByExecutionId(execution.getId()).orElseThrow().getStatus())
                .isEqualTo(JobStatus.PENDING);
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(execution.getId()))
                .extracting(ExecutionStep::getNodeKey, ExecutionStep::getStatus)
                .containsExactly(tuple("trigger", StepStatus.SUCCEEDED), tuple("slow", StepStatus.FAILED));
    }

    @Test
    void retryableFailureIsRetriedWithoutRepeatingSucceededSteps() {
        TestWorkflow workflow = workflow(
                user(),
                SubscriptionMode.MANUAL,
                new WorkflowSettings(null, null, Duration.ofMillis(1), 3),
                trigger("area.manual", "first"),
                reaction("first", "test.echo", Map.of("n", 1), "flaky"),
                reaction("flaky", "test.flaky", Map.of("failures", 1), null));
        UUID executionId =
                intake.accept(workflow.subscriptionId(), "event", Map.of()).orElseThrow();

        runner.run(queue.claim("worker-test").orElseThrow());
        assertThat(executions.findById(executionId).orElseThrow().getStatus()).isEqualTo(ExecutionStatus.RUNNING);
        assertThat(jobs.findByExecutionId(executionId).orElseThrow().getStatus())
                .isEqualTo(JobStatus.PENDING);

        makeDue(executionId);
        ClaimedJob retry = queue.claim("worker-test").orElseThrow();
        assertThat(retry.attempt()).isEqualTo(2);
        runner.run(retry);

        Execution execution = executions.findById(executionId).orElseThrow();
        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.SUCCEEDED);
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId))
                .extracting(ExecutionStep::getNodeKey, ExecutionStep::getAttempt, ExecutionStep::getStatus)
                .containsExactly(
                        tuple("trigger", 1, StepStatus.SUCCEEDED),
                        tuple("first", 1, StepStatus.SUCCEEDED),
                        tuple("flaky", 1, StepStatus.FAILED),
                        tuple("flaky", 2, StepStatus.SUCCEEDED));
        assertThat(FakeRunners.CALLS).extracting(StepContext::nodeKey).containsExactly("first", "flaky", "flaky");
    }

    @Test
    void lastAttemptFailsTheExecution() {
        TestWorkflow workflow = workflow(
                user(),
                SubscriptionMode.MANUAL,
                new WorkflowSettings(null, null, Duration.ofMillis(1), 2),
                trigger("area.manual", "flaky"),
                reaction("flaky", "test.flaky", Map.of("failures", 5), null));
        UUID executionId =
                intake.accept(workflow.subscriptionId(), "event", Map.of()).orElseThrow();

        runner.run(queue.claim("worker-test").orElseThrow());
        makeDue(executionId);
        runner.run(queue.claim("worker-test").orElseThrow());

        Execution execution = executions.findById(executionId).orElseThrow();
        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.FAILED);
        assertThat(execution.getError()).isEqualTo("flaky: Service unavailable");
        assertThat(FakeRunners.FLAKY_CALLS.get()).isEqualTo(2);
    }

    @Test
    void runUsesTheVersionItWasCreatedWith() {
        TestWorkflow workflow =
                workflow(user(), trigger("area.manual", "send"), reaction("send", "test.echo", Map.of("v", 1), null));
        UUID executionId =
                intake.accept(workflow.subscriptionId(), "event", Map.of()).orElseThrow();
        newVersion(
                workflow.workflowId(),
                WorkflowSettings.DEFAULTS,
                trigger("area.manual", "send"),
                reaction("send", "test.echo", Map.of("v", 2), null));

        runner.run(queue.claim("worker-test").orElseThrow());

        assertThat(executions.findById(executionId).orElseThrow().getWorkflowVersionId())
                .isEqualTo(workflow.versionId());
        assertThat(FakeRunners.CALLS)
                .singleElement()
                .satisfies(call -> assertThat(call.config()).containsEntry("v", 1));
    }

    @Test
    void stepsLeftRunningOnTheLastAttemptAreMarkedFailedWhenGivingUp() {
        TestWorkflow workflow = workflow(
                user(),
                SubscriptionMode.MANUAL,
                new WorkflowSettings(null, null, null, 1),
                trigger("area.manual", "send"),
                reaction("send", "test.echo", Map.of(), null));
        UUID executionId =
                intake.accept(workflow.subscriptionId(), "event", Map.of()).orElseThrow();
        ClaimedJob crashed = queue.claim("worker-a").orElseThrow();
        steps.save(new ExecutionStep(executionId, "send", crashed.attempt()));
        Job job = jobs.findById(crashed.jobId()).orElseThrow();
        job.setLockedUntil(Instant.now().minusSeconds(1));
        jobs.save(job);

        runner.run(queue.claim("worker-b").orElseThrow());

        assertThat(executions.findById(executionId).orElseThrow().getError()).isEqualTo("Gave up after 1 attempts");
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId))
                .extracting(ExecutionStep::getNodeKey, ExecutionStep::getStatus, ExecutionStep::getError)
                .containsExactly(tuple("send", StepStatus.FAILED, "Interrupted: the worker stopped"));
        assertThat(FakeRunners.CALLS).isEmpty();
    }

    @Test
    void idempotentReactionLeftRunningByAStoppedWorkerIsRunAgain() {
        UUID executionId = crashDuring(reaction("send", "test.slow.idempotent", Map.of("millis", 0), null));

        runner.run(queue.claim("worker-b").orElseThrow());

        assertThat(executions.findById(executionId).orElseThrow().getStatus()).isEqualTo(ExecutionStatus.SUCCEEDED);
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId))
                .filteredOn(step -> step.getNodeKey().equals("send"))
                .extracting(ExecutionStep::getAttempt, ExecutionStep::getStatus)
                .containsExactlyInAnyOrder(tuple(1, StepStatus.FAILED), tuple(2, StepStatus.SUCCEEDED));
    }

    @Test
    void reactionLeftRunningByAStoppedWorkerIsNotRunAgainUnlessIdempotent() {
        UUID executionId = crashDuring(reaction("send", "test.echo", Map.of(), null));

        runner.run(queue.claim("worker-b").orElseThrow());

        Execution execution = executions.findById(executionId).orElseThrow();
        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.FAILED);
        assertThat(execution.getError()).isEqualTo("send: not retried: the reaction may still have run");
        assertThat(jobs.findByExecutionId(executionId).orElseThrow().getStatus())
                .isEqualTo(JobStatus.FAILED);
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId))
                .extracting(ExecutionStep::getNodeKey, ExecutionStep::getStatus)
                .containsExactly(tuple("send", StepStatus.FAILED));
        assertThat(FakeRunners.CALLS).isEmpty();
    }

    /**
     * Queues an execution whose worker crashed while running {@code send}: the step is left running
     * and the lease has expired.
     */
    private UUID crashDuring(NodeSpec send) {
        TestWorkflow workflow = workflow(user(), trigger("area.manual", "send"), send);
        UUID executionId =
                intake.accept(workflow.subscriptionId(), "event", Map.of()).orElseThrow();
        ClaimedJob crashed = queue.claim("worker-a").orElseThrow();
        steps.save(new ExecutionStep(executionId, "send", crashed.attempt()));
        Job job = jobs.findById(crashed.jobId()).orElseThrow();
        job.setLockedUntil(Instant.now().minusSeconds(1));
        jobs.save(job);
        return executionId;
    }

    private void makeDue(UUID executionId) {
        Job job = jobs.findByExecutionId(executionId).orElseThrow();
        job.setAvailableAt(Instant.now().minusSeconds(1));
        jobs.save(job);
    }

    /** A runner of its own, so stopping it leaves the shared one working for the other tests. */
    private ExecutionRunner separateRunner() {
        return beanFactory.createBean(ExecutionRunner.class);
    }

    private TestWorkflow slowThenEcho(int millis) {
        return slowThenEcho(millis, WorkflowSettings.DEFAULTS);
    }

    private TestWorkflow slowThenEcho(int millis, WorkflowSettings settings) {
        return workflow(
                user(),
                SubscriptionMode.MANUAL,
                settings,
                trigger("area.manual", "slow"),
                reaction("slow", "test.slow", Map.of("millis", millis), "echo"),
                reaction("echo", "test.echo", Map.of(), null));
    }

    private void assertLeftForALaterAttempt(UUID executionId) {
        assertThat(executions.findById(executionId).orElseThrow().getStatus()).isEqualTo(ExecutionStatus.RUNNING);
        Job job = jobs.findByExecutionId(executionId).orElseThrow();
        assertThat(job.getStatus()).isEqualTo(JobStatus.RUNNING);
        assertThat(job.getLockedBy()).isEqualTo("worker-test");
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId))
                .noneMatch(step -> step.getStatus() == StepStatus.FAILED);
        assertThat(FakeRunners.CALLS).noneMatch(call -> call.nodeKey().equals("echo"));
    }

    /** Waits until the {@code slow} step of the execution has started. */
    private void awaitSlowStep(UUID executionId) {
        await().atMost(Duration.ofSeconds(5))
                .pollInterval(Duration.ofMillis(20))
                .until(() -> steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId).stream()
                        .anyMatch(step -> step.getNodeKey().equals("slow")));
    }

    @Test
    void stoppedRunnerLeavesTheExecutionToALaterAttempt() {
        UUID executionId = intake.accept(
                        slowThenEcho(0).subscriptionId(), UUID.randomUUID().toString(), Map.of())
                .orElseThrow();
        ExecutionRunner stopped = separateRunner();
        stopped.stop();

        stopped.run(queue.claim("worker-test").orElseThrow());

        assertLeftForALaterAttempt(executionId);
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId))
                .isEmpty();
    }

    @Test
    void stoppingDuringAStepDoesNotFailTheExecution() throws InterruptedException {
        UUID executionId = intake.accept(
                        slowThenEcho(10_000).subscriptionId(), UUID.randomUUID().toString(), Map.of())
                .orElseThrow();
        ExecutionRunner runner = separateRunner();
        ClaimedJob job = queue.claim("worker-test").orElseThrow();
        Thread worker = Thread.ofVirtual().start(() -> runner.run(job));
        awaitSlowStep(executionId);

        runner.stop();
        worker.join(Duration.ofSeconds(5));

        assertThat(worker.isAlive()).isFalse();
        assertLeftForALaterAttempt(executionId);
        // test.slow ignores the interrupt and returns; the next step does not start on the stopped runner
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId))
                .extracting(ExecutionStep::getNodeKey, ExecutionStep::getStatus)
                .containsExactly(tuple("trigger", StepStatus.SUCCEEDED), tuple("slow", StepStatus.SUCCEEDED));
    }

    private TestWorkflow slowStepWithShortLease(int millis) {
        return slowThenEcho(millis, new WorkflowSettings(Duration.ofSeconds(10), Duration.ofMillis(300), null, 1));
    }

    @Test
    void stepLongerThanTheLeaseKeepsTheJob() throws InterruptedException {
        UUID executionId = intake.accept(
                        slowStepWithShortLease(1_500).subscriptionId(),
                        UUID.randomUUID().toString(),
                        Map.of())
                .orElseThrow();
        ClaimedJob job = queue.claim("worker-test").orElseThrow();
        List<UUID> takenByOthers = new CopyOnWriteArrayList<>();
        AtomicBoolean running = new AtomicBoolean(true);
        Thread other = Thread.ofVirtual().start(() -> {
            while (running.get()) {
                queue.claim("worker-other").ifPresent(claimed -> takenByOthers.add(claimed.jobId()));
                try {
                    //noinspection BusyWait as it is the goal of the test
                    Thread.sleep(50);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });

        runner.run(job);
        running.set(false);
        other.join(Duration.ofSeconds(5));

        assertThat(takenByOthers).doesNotContain(job.jobId());
        assertThat(executions.findById(executionId).orElseThrow().getStatus()).isEqualTo(ExecutionStatus.SUCCEEDED);
        assertThat(FakeRunners.CALLS)
                .filteredOn(call -> call.nodeKey().equals("slow"))
                .hasSize(1);
    }

    @Test
    void jobTakenOverDuringAStepRecordsNothing() throws InterruptedException {
        UUID executionId = intake.accept(
                        slowStepWithShortLease(5_000).subscriptionId(),
                        UUID.randomUUID().toString(),
                        Map.of())
                .orElseThrow();
        ClaimedJob job = queue.claim("worker-test").orElseThrow();
        Thread worker = Thread.ofVirtual().start(() -> runner.run(job));
        awaitSlowStep(executionId);

        Job taken = jobs.findById(job.jobId()).orElseThrow();
        taken.setLockedBy("worker-other");
        jobs.save(taken);
        worker.join(Duration.ofSeconds(3));

        assertThat(worker.isAlive()).isFalse();
        assertThat(executions.findById(executionId).orElseThrow().getStatus()).isEqualTo(ExecutionStatus.RUNNING);
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId))
                .extracting(ExecutionStep::getNodeKey, ExecutionStep::getStatus)
                .containsExactly(tuple("trigger", StepStatus.SUCCEEDED), tuple("slow", StepStatus.RUNNING));
        assertThat(FakeRunners.CALLS).noneMatch(call -> call.nodeKey().equals("echo"));
    }

    @Test
    void workerThatLostTheJobDoesNotRecordTheFailureOfItsStep() {
        TestWorkflow workflow =
                workflow(user(), trigger("area.manual", "send"), reaction("send", "test.fail", Map.of(), null));
        UUID executionId =
                intake.accept(workflow.subscriptionId(), "event", Map.of()).orElseThrow();
        ClaimedJob job = queue.claim("worker-test").orElseThrow();
        FakeRunners.ON_CALL = _ -> {
            Job taken = jobs.findById(job.jobId()).orElseThrow();
            taken.setLockedBy("worker-other");
            jobs.save(taken);
        };

        runner.run(job);

        Execution execution = executions.findById(executionId).orElseThrow();
        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.RUNNING);
        assertThat(execution.getError()).isNull();
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId))
                .extracting(ExecutionStep::getNodeKey, ExecutionStep::getStatus)
                .containsExactly(tuple("trigger", StepStatus.SUCCEEDED), tuple("send", StepStatus.RUNNING));
        Job taken = jobs.findById(job.jobId()).orElseThrow();
        assertThat(taken.getStatus()).isEqualTo(JobStatus.RUNNING);
        assertThat(taken.getLockedBy()).isEqualTo("worker-other");
    }

    /** The cancel case: another writer ends the execution while the worker runs it. */
    @Test
    void executionCancelledDuringTheRunIsNotOverwritten() {
        TestWorkflow workflow =
                workflow(user(), trigger("area.manual", "send"), reaction("send", "test.echo", Map.of(), null));
        UUID executionId =
                intake.accept(workflow.subscriptionId(), "event", Map.of()).orElseThrow();
        FakeRunners.ON_CALL = context -> {
            Execution cancelled = executions.findById(context.executionId()).orElseThrow();
            cancelled.setStatus(ExecutionStatus.CANCELLED);
            cancelled.setFinishedAt(Instant.now());
            executions.save(cancelled);
        };

        runner.run(queue.claim("worker-test").orElseThrow());

        assertThat(executions.findById(executionId).orElseThrow().getStatus()).isEqualTo(ExecutionStatus.CANCELLED);
        assertThat(jobs.findByExecutionId(executionId).orElseThrow().getStatus())
                .isEqualTo(JobStatus.RUNNING);

        Job job = jobs.findByExecutionId(executionId).orElseThrow();
        job.setLockedUntil(Instant.now().minusSeconds(1));
        jobs.save(job);
        runner.run(queue.claim("worker-test").orElseThrow());

        assertThat(executions.findById(executionId).orElseThrow().getStatus()).isEqualTo(ExecutionStatus.CANCELLED);
        assertThat(jobs.findByExecutionId(executionId).orElseThrow().getStatus())
                .isEqualTo(JobStatus.FAILED);
    }
}
