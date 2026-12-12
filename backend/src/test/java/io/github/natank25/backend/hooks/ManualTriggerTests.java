package io.github.natank25.backend.hooks;

import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.reaction;
import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.trigger;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.natank25.backend.execution.ExecutionRepository;
import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import io.github.natank25.backend.workflow.Workflow;
import io.github.natank25.backend.workflow.WorkflowNotFoundException;
import io.github.natank25.backend.workflow.WorkflowSettings;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ManualTriggerTests extends EngineIntegrationTest {

    @Autowired
    private ManualTrigger manualTrigger;

    @Autowired
    private ExecutionRepository executions;

    @Test
    void queuesAnExecutionForTheOwner() {
        UUID owner = user();
        TestWorkflow workflow =
                workflow(owner, trigger("area.manual", "notify"), reaction("notify", "area.notify", Map.of(), null));

        UUID executionId = manualTrigger.fire(owner, workflow.workflowId(), Map.of("text", "status"));

        assertThat(executions.findById(executionId)).isPresent();
    }

    @Test
    void eachCallStartsANewExecution() {
        UUID owner = user();
        TestWorkflow workflow = workflow(owner, trigger("area.manual", null));

        assertThat(manualTrigger.fire(owner, workflow.workflowId(), Map.of()))
                .isNotEqualTo(manualTrigger.fire(owner, workflow.workflowId(), Map.of()));
    }

    @Test
    void anotherUsersWorkflowIsNotFound() {
        TestWorkflow workflow = workflow(user(), trigger("area.manual", null));

        assertThatThrownBy(() -> manualTrigger.fire(user(), workflow.workflowId(), Map.of()))
                .isInstanceOf(WorkflowNotFoundException.class);
        assertThatThrownBy(() -> manualTrigger.fire(user(), UUID.randomUUID(), Map.of()))
                .isInstanceOf(WorkflowNotFoundException.class);
    }

    @Test
    void disabledOrNonManualWorkflowCannotBeTriggered() {
        UUID owner = user();
        TestWorkflow disabled = workflow(owner, trigger("area.manual", null));
        setEnabled(disabled.workflowId(), false);
        TestWorkflow scheduled =
                workflow(owner, SubscriptionMode.SCHEDULE, WorkflowSettings.DEFAULTS, trigger("timer.every", null));

        assertThatThrownBy(() -> manualTrigger.fire(owner, disabled.workflowId(), Map.of()))
                .isInstanceOf(WorkflowNotTriggerableException.class)
                .hasMessageContaining("disabled");
        assertThatThrownBy(() -> manualTrigger.fire(owner, scheduled.workflowId(), Map.of()))
                .isInstanceOf(WorkflowNotTriggerableException.class)
                .hasMessageContaining("its action is not manual");
    }

    @Test
    void workflowWithoutASavedVersionCannotBeTriggered() {
        UUID owner = user();
        TestWorkflow unsaved = workflow(owner, trigger("area.manual", null));
        Workflow workflow = workflows.findById(unsaved.workflowId()).orElseThrow();
        workflow.setCurrentVersionId(null);
        workflows.save(workflow);

        assertThatThrownBy(() -> manualTrigger.fire(owner, unsaved.workflowId(), Map.of()))
                .isInstanceOf(WorkflowNotTriggerableException.class)
                .hasMessageContaining("no saved version");
    }
}
