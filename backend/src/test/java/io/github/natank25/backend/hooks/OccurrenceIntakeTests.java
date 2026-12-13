package io.github.natank25.backend.hooks;

import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.reaction;
import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.trigger;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.execution.Execution;
import io.github.natank25.backend.execution.ExecutionRepository;
import io.github.natank25.backend.execution.ExecutionStatus;
import io.github.natank25.backend.execution.Job;
import io.github.natank25.backend.execution.JobRepository;
import io.github.natank25.backend.execution.JobStatus;
import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

class OccurrenceIntakeTests extends EngineIntegrationTest {

    @Autowired
    private OccurrenceIntake intake;

    @Autowired
    private OccurrenceRepository occurrences;

    @Autowired
    private ExecutionRepository executions;

    @MockitoSpyBean
    private JobRepository jobs;

    private TestWorkflow mailWorkflow() {
        return workflow(user(), trigger("area.manual", "notify"), reaction("notify", "area.notify", Map.of(), null));
    }

    @Test
    void recordsOccurrenceAndQueuesExecutionOfTheCurrentVersion() {
        TestWorkflow workflow = mailWorkflow();

        UUID executionId = intake.accept(workflow.subscriptionId(), "event-1", Map.of("subject", "Hi"))
                .orElseThrow();

        Execution execution = executions.findById(executionId).orElseThrow();
        assertThat(execution.getStatus()).isEqualTo(ExecutionStatus.QUEUED);
        assertThat(execution.getWorkflowVersionId()).isEqualTo(workflow.versionId());
        assertThat(occurrences
                        .findById(execution.getOccurrenceId())
                        .orElseThrow()
                        .getPayload())
                .containsEntry("subject", "Hi");
        Job job = jobs.findAll().stream()
                .filter(found -> found.getExecutionId().equals(executionId))
                .findFirst()
                .orElseThrow();
        assertThat(job.getStatus()).isEqualTo(JobStatus.PENDING);
        assertThat(job.getAttempts()).isZero();
    }

    @Test
    void sameEventDeliveredTwiceCreatesOneExecution() {
        TestWorkflow workflow = mailWorkflow();

        Optional<UUID> first = intake.accept(workflow.subscriptionId(), "event-1", Map.of());
        Optional<UUID> second = intake.accept(workflow.subscriptionId(), "event-1", Map.of());

        assertThat(first).isPresent();
        assertThat(second).isEmpty();
        assertThat(executionsOf(workflow)).isEqualTo(1);
    }

    @Test
    void failureAfterTheOccurrenceRollsEverythingBack() {
        TestWorkflow workflow = mailWorkflow();
        doThrow(new IllegalStateException("queue down")).when(jobs).save(any(Job.class));

        assertThatThrownBy(() -> intake.accept(workflow.subscriptionId(), "event-1", Map.of()))
                .hasMessage("queue down");

        assertThat(occurrences.findAll())
                .noneMatch(occurrence -> occurrence.getSubscriptionId().equals(workflow.subscriptionId()));
        assertThat(executionsOf(workflow)).isZero();
    }

    @Test
    void disabledWorkflowStartsNothing() {
        TestWorkflow workflow = mailWorkflow();
        setEnabled(workflow.workflowId(), false);

        assertThat(intake.accept(workflow.subscriptionId(), "event-1", Map.of()))
                .isEmpty();
        assertThat(occurrences.findAll())
                .noneMatch(occurrence -> occurrence.getSubscriptionId().equals(workflow.subscriptionId()));
    }

    @Test
    void workflowUsingADisabledServiceStartsNothing() {
        TestWorkflow workflow = mailWorkflow();
        disableService("area");

        assertThat(intake.accept(workflow.subscriptionId(), "event-1", Map.of()))
                .isEmpty();
        assertThat(executionsOf(workflow)).isZero();
    }

    @Test
    void workflowOfADisabledOwnerStartsNothing() {
        UUID ownerId = user();
        TestWorkflow workflow =
                workflow(ownerId, trigger("area.manual", "notify"), reaction("notify", "area.notify", Map.of(), null));
        User owner = users.findById(ownerId).orElseThrow();
        owner.setDisabledAt(Instant.now());
        users.save(owner);

        assertThat(intake.accept(workflow.subscriptionId(), "event-1", Map.of()))
                .isEmpty();
        assertThat(occurrences.findAll())
                .noneMatch(occurrence -> occurrence.getSubscriptionId().equals(workflow.subscriptionId()));
    }

    private long executionsOf(TestWorkflow workflow) {
        return executions.findAll().stream()
                .filter(execution -> execution.getWorkflowVersionId().equals(workflow.versionId()))
                .count();
    }
}
