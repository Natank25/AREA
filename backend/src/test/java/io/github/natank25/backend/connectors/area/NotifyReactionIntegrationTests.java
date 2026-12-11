package io.github.natank25.backend.connectors.area;

import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.reaction;
import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.trigger;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.execution.ClaimedJob;
import io.github.natank25.backend.execution.Execution;
import io.github.natank25.backend.execution.ExecutionRepository;
import io.github.natank25.backend.execution.ExecutionRunner;
import io.github.natank25.backend.execution.ExecutionStatus;
import io.github.natank25.backend.execution.ExecutionStep;
import io.github.natank25.backend.execution.ExecutionStepRepository;
import io.github.natank25.backend.execution.Job;
import io.github.natank25.backend.execution.JobQueue;
import io.github.natank25.backend.execution.JobRepository;
import io.github.natank25.backend.execution.StepStatus;
import io.github.natank25.backend.hooks.ManualTrigger;
import io.github.natank25.backend.notification.NotificationService;
import io.github.natank25.backend.notification.NotificationView;
import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

/** {@code area.notify} run by the execution engine, as in the status-report workflow of docs/product-scope.md. */
class NotifyReactionIntegrationTests extends EngineIntegrationTest {

    private static final Map<String, Object> CONFIG =
            Map.of("title", "Status report sent", "body", "{{ trigger.text }}");

    @Autowired
    private ManualTrigger manualTrigger;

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
    private NotificationService notifications;

    @Test
    void notifiesTheOwnerWithTheResolvedText() {
        UUID owner = user();
        UUID executionId = fire(owner, CONFIG);

        runner.run(queue.claim("worker-test").orElseThrow());

        assertThat(status(executionId)).isEqualTo(ExecutionStatus.SUCCEEDED);
        List<NotificationView> sent = sentTo(owner);
        assertThat(sent).singleElement().satisfies(notification -> {
            assertThat(notification.title()).isEqualTo("Status report sent");
            assertThat(notification.body()).isEqualTo("Week 50: all green");
            assertThat(notification.executionId()).isEqualTo(executionId);
        });
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId))
                .filteredOn(step -> step.getNodeKey().equals("notify"))
                .singleElement()
                .extracting(ExecutionStep::getOutput)
                .isEqualTo(Map.of("notificationId", sent.getFirst().id().toString()));
    }

    @Test
    void stepRunAgainAfterAWorkerCrashDoesNotNotifyTwice() {
        UUID owner = user();
        UUID executionId = fire(owner, CONFIG);
        ClaimedJob crashed = queue.claim("worker-a").orElseThrow();
        steps.save(new ExecutionStep(executionId, "notify", crashed.attempt()));
        NotificationView sentBeforeTheCrash =
                notifications.create(owner, executionId, "notify", "Status report sent", "Week 50: all green");
        Job job = jobs.findById(crashed.jobId()).orElseThrow();
        job.setLockedUntil(Instant.now().minusSeconds(1));
        jobs.save(job);

        runner.run(queue.claim("worker-b").orElseThrow());

        assertThat(status(executionId)).isEqualTo(ExecutionStatus.SUCCEEDED);
        assertThat(sentTo(owner)).extracting(NotificationView::id).containsExactly(sentBeforeTheCrash.id());
    }

    @Test
    void missingTitleFailsTheExecution() {
        UUID owner = user();
        UUID executionId = fire(owner, Map.of("body", "{{ trigger.text }}"));

        runner.run(queue.claim("worker-test").orElseThrow());

        Execution execution = executions.findById(executionId).orElseThrow();
        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.FAILED);
        assertThat(execution.getError()).isEqualTo("notify: area.notify needs a 'title'");
        assertThat(steps.findByExecutionIdOrderByStartedAtAscAttemptAsc(executionId))
                .filteredOn(step -> step.getNodeKey().equals("notify"))
                .extracting(ExecutionStep::getStatus)
                .containsExactly(StepStatus.FAILED);
        assertThat(sentTo(owner)).isEmpty();
    }

    private UUID fire(UUID owner, Map<String, Object> config) {
        TestWorkflow workflow = workflow(
                owner, trigger("area.manual", "notify"), reaction("notify", NotifyReaction.TYPE_KEY, config, null));
        return manualTrigger.fire(owner, workflow.workflowId(), Map.of("text", "Week 50: all green"));
    }

    private ExecutionStatus status(UUID executionId) {
        return executions.findById(executionId).orElseThrow().getStatus();
    }

    private List<NotificationView> sentTo(UUID owner) {
        return notifications.list(owner, false, PageRequest.of(0, 20)).getContent();
    }
}
