package io.github.natank25.backend.hooks;

import io.github.natank25.backend.common.LocalizedMessage;
import io.github.natank25.backend.workflow.Workflow;
import io.github.natank25.backend.workflow.WorkflowNotFoundException;
import io.github.natank25.backend.workflow.WorkflowRepository;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Starts a workflow whose trigger is manual, for {@code POST /workflows/{workflowId}/run}. */
@Service
public class ManualTrigger {

    private final WorkflowRepository workflows;
    private final SubscriptionRepository subscriptions;
    private final OccurrenceIntake intake;

    public ManualTrigger(WorkflowRepository workflows, SubscriptionRepository subscriptions, OccurrenceIntake intake) {
        this.workflows = workflows;
        this.subscriptions = subscriptions;
        this.intake = intake;
    }

    /**
     * Queues an execution of the owner's workflow, with {@code input} as the trigger's output.
     *
     * @return the id of the queued execution
     * @throws WorkflowNotFoundException when the workflow does not exist or belongs to another user
     * @throws WorkflowNotTriggerableException when it is disabled, has no saved version, is not manual,
     *     or its owner or a service it uses is disabled
     */
    @Transactional
    public UUID fire(UUID ownerId, UUID workflowId, Map<String, Object> input) {
        Workflow workflow = workflows
                .findByIdAndOwnerId(workflowId, ownerId)
                .orElseThrow(() -> new WorkflowNotFoundException(workflowId));
        if (!workflow.isEnabled()) {
            throw new WorkflowNotTriggerableException(
                    workflowId, LocalizedMessage.of("error.workflow.reason.disabled", "the workflow is disabled"));
        }
        if (workflow.getCurrentVersionId() == null) {
            throw new WorkflowNotTriggerableException(
                    workflowId,
                    LocalizedMessage.of("error.workflow.reason.noVersion", "the workflow has no saved version"));
        }
        Subscription subscription = subscriptions
                .findByWorkflowId(workflowId)
                .filter(found -> found.getMode() == SubscriptionMode.MANUAL)
                .orElseThrow(() -> new WorkflowNotTriggerableException(
                        workflowId,
                        LocalizedMessage.of("error.workflow.reason.notManual", "its action is not manual")));
        return intake.accept(subscription.getId(), UUID.randomUUID().toString(), input)
                .orElseThrow(() -> new WorkflowNotTriggerableException(
                        workflowId,
                        LocalizedMessage.of(
                                "error.workflow.reason.ownerOrServiceDisabled",
                                "its owner or a service it uses is disabled")));
    }
}
