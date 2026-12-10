package io.github.natank25.backend.worker;

import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.reaction;
import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.trigger;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.execution.ExecutionRepository;
import io.github.natank25.backend.execution.ExecutionStatus;
import io.github.natank25.backend.execution.ExecutionStepRepository;
import io.github.natank25.backend.hooks.ManualTrigger;
import io.github.natank25.backend.hooks.Subscription;
import io.github.natank25.backend.hooks.SubscriptionMode;
import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import io.github.natank25.backend.testsupport.FakeRunners;
import io.github.natank25.backend.workflow.WorkflowSettings;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@ActiveProfiles(value = "worker", inheritProfiles = false)
@TestPropertySource(properties = "area.worker.poll-interval=PT0.1S")
@Import(FakeRunners.class)
@DirtiesContext // closes the worker, so it does not take the jobs of later tests
class JobWorkerIntegrationTests extends EngineIntegrationTest {

    @Autowired
    private ManualTrigger manualTrigger;

    @Autowired
    private ExecutionRepository executions;

    @Autowired
    private ExecutionStepRepository steps;

    @Test
    void workerRunsQueuedExecutionsToTheEnd() throws InterruptedException {
        UUID owner = user();
        TestWorkflow ok =
                workflow(owner, trigger("area.manual", "send"), reaction("send", "test.echo", Map.of(), null));
        TestWorkflow broken =
                workflow(owner, trigger("area.manual", "send"), reaction("send", "test.fail", Map.of(), null));

        UUID failing = manualTrigger.fire(owner, broken.workflowId(), Map.of());
        UUID succeeding = manualTrigger.fire(owner, ok.workflowId(), Map.of("text", "status"));

        assertThat(awaitStatus(succeeding)).isEqualTo(ExecutionStatus.SUCCEEDED);
        assertThat(awaitStatus(failing)).isEqualTo(ExecutionStatus.FAILED);
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(succeeding))
                .hasSize(2)
                .first()
                .satisfies(step -> assertThat(step.getOutput()).containsEntry("text", "status"));
    }

    @Test
    void workerFiresADueScheduleAndRunsItsExecution() throws InterruptedException {
        TestWorkflow workflow = workflow(
                user(),
                SubscriptionMode.SCHEDULE,
                WorkflowSettings.DEFAULTS,
                trigger("timer.every", Map.of("every", "PT1H"), "send"),
                reaction("send", "test.echo", Map.of("at", "{{ trigger.scheduledAt }}"), null));
        Subscription subscription =
                subscriptions.findById(workflow.subscriptionId()).orElseThrow();
        subscription.setNextRunAt(Instant.now().minusSeconds(1));
        subscriptions.save(subscription);

        UUID executionId = awaitExecution(workflow);

        assertThat(awaitStatus(executionId)).isEqualTo(ExecutionStatus.SUCCEEDED);
    }

    private UUID awaitExecution(TestWorkflow workflow) throws InterruptedException {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(15));
        while (Instant.now().isBefore(deadline)) {
            var found = executions.findAll().stream()
                    .filter(execution -> execution.getWorkflowVersionId().equals(workflow.versionId()))
                    .findFirst();
            if (found.isPresent()) {
                return found.get().getId();
            }
            Thread.sleep(50);
        }
        throw new AssertionError("No execution was created");
    }

    private ExecutionStatus awaitStatus(UUID executionId) throws InterruptedException {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(15));
        ExecutionStatus status;
        do {
            status = executions.findById(executionId).orElseThrow().getStatus();
            if (status == ExecutionStatus.SUCCEEDED || status == ExecutionStatus.FAILED) {
                return status;
            }
            Thread.sleep(50);
        } while (Instant.now().isBefore(deadline));
        return status;
    }
}
