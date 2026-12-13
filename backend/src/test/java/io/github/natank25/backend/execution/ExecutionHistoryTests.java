package io.github.natank25.backend.execution;

import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.condition;
import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.reaction;
import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.trigger;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import io.github.natank25.backend.connectors.area.ContainsCondition;
import io.github.natank25.backend.hooks.ManualTrigger;
import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import io.github.natank25.backend.testsupport.FakeRunners;
import io.github.natank25.backend.workflow.WorkflowNotFoundException;
import io.github.natank25.backend.workflow.WorkflowSettings;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import(FakeRunners.class)
class ExecutionHistoryTests extends EngineIntegrationTest {

    @Autowired
    private ExecutionHistory history;

    @Autowired
    private ManualTrigger manualTrigger;

    @Autowired
    private JobQueue queue;

    @Autowired
    private ExecutionRunner runner;

    private UUID runNext() {
        ClaimedJob job = queue.claim("worker-test").orElseThrow();
        runner.run(job);
        return job.executionId();
    }

    @Test
    void listsRunsOfTheOwnersWorkflowNewestFirst() {
        UUID owner = user();
        TestWorkflow workflow = workflow(owner, trigger("area.manual", null));
        UUID first = manualTrigger.fire(owner, workflow.workflowId(), Map.of());
        UUID second = manualTrigger.fire(owner, workflow.workflowId(), Map.of());

        assertThat(history.listForWorkflow(owner, workflow.workflowId()))
                .extracting(ExecutionSummary::id)
                .containsExactly(second, first);
        assertThat(history.listForWorkflow(owner, workflow.workflowId()))
                .allMatch(summary -> summary.workflowId().equals(workflow.workflowId()))
                .allMatch(summary -> summary.status() == ExecutionStatus.QUEUED);
    }

    @Test
    void readsARunWithItsStepsConditionResultAndErrors() {
        UUID owner = user();
        TestWorkflow workflow = workflow(
                owner,
                trigger("area.manual", "check"),
                condition(
                        "check",
                        ContainsCondition.TYPE_KEY,
                        Map.of("value", "{{ trigger.subject }}", "contains", "urgent"),
                        "fail",
                        null),
                reaction("fail", "test.fail", Map.of(), null));
        manualTrigger.fire(owner, workflow.workflowId(), Map.of("subject", "urgent"));
        UUID executionId = runNext();

        ExecutionDetail detail = history.get(owner, executionId);

        assertThat(detail.execution().status()).isEqualTo(ExecutionStatus.FAILED);
        assertThat(detail.execution().error()).isEqualTo("fail: Service refused the request");
        assertThat(detail.execution().workflowId()).isEqualTo(workflow.workflowId());
        assertThat(detail.steps())
                .extracting(
                        ExecutionDetail.Step::nodeKey,
                        ExecutionDetail.Step::status,
                        ExecutionDetail.Step::conditionResult)
                .containsExactly(
                        tuple("trigger", StepStatus.SUCCEEDED, null),
                        tuple("check", StepStatus.SUCCEEDED, true),
                        tuple("fail", StepStatus.FAILED, null));
        assertThat(detail.steps().get(2).error()).isEqualTo("Service refused the request");
    }

    @Test
    void anotherUsersWorkflowAndRunsAreNotFound() {
        UUID owner = user();
        UUID stranger = user();
        TestWorkflow workflow = workflow(owner, trigger("area.manual", null));
        UUID executionId = manualTrigger.fire(owner, workflow.workflowId(), Map.of());

        assertThatThrownBy(() -> history.listForWorkflow(stranger, workflow.workflowId()))
                .isInstanceOf(WorkflowNotFoundException.class);
        assertThatThrownBy(() -> history.get(stranger, executionId)).isInstanceOf(ExecutionNotFoundException.class);
        assertThatThrownBy(() -> history.get(owner, UUID.randomUUID())).isInstanceOf(ExecutionNotFoundException.class);
        assertThat(history.listForWorkflow(
                        stranger,
                        workflow(stranger, trigger("area.manual", null)).workflowId()))
                .isEmpty();
    }

    @Test
    void runKeepsItsVersionWhenTheWorkflowIsEditedMeanwhile() {
        UUID owner = user();
        TestWorkflow workflow =
                workflow(owner, trigger("area.manual", "send"), reaction("send", "test.echo", Map.of("v", 1), null));
        UUID executionId = manualTrigger.fire(owner, workflow.workflowId(), Map.of());
        UUID newVersion = newVersion(
                workflow.workflowId(),
                WorkflowSettings.DEFAULTS,
                trigger("area.manual", "send"),
                reaction("send", "test.echo", Map.of("v", 2), null));
        runNext();

        ExecutionDetail detail = history.get(owner, executionId);

        assertThat(detail.execution().workflowVersionId())
                .isEqualTo(workflow.versionId())
                .isNotEqualTo(newVersion);
        assertThat(detail.steps().get(1).output()).containsEntry("v", 1);
    }
}
