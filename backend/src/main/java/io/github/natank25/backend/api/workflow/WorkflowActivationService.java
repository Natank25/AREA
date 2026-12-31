package io.github.natank25.backend.api.workflow;

import io.github.natank25.backend.catalog.CatalogServiceRepository;
import io.github.natank25.backend.common.LocalizedMessage;
import io.github.natank25.backend.connectors.PolledTrigger;
import io.github.natank25.backend.connectors.ScheduledTrigger;
import io.github.natank25.backend.hooks.Subscription;
import io.github.natank25.backend.hooks.SubscriptionMode;
import io.github.natank25.backend.hooks.SubscriptionRepository;
import io.github.natank25.backend.hooks.WorkflowNotTriggerableException;
import io.github.natank25.backend.workflow.InvalidWorkflowDefinitionException;
import io.github.natank25.backend.workflow.Node;
import io.github.natank25.backend.workflow.NodeKind;
import io.github.natank25.backend.workflow.NodeRepository;
import io.github.natank25.backend.workflow.Workflow;
import io.github.natank25.backend.workflow.WorkflowNotFoundException;
import io.github.natank25.backend.workflow.WorkflowRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("api")
public class WorkflowActivationService {

    /** The type key of {@code connectors.area.ManualAction}, kept here so the API does not depend on it. */
    private static final String MANUAL_TRIGGER = "area.manual";

    private final WorkflowRepository workflows;
    private final NodeRepository nodes;
    private final SubscriptionRepository subscriptions;
    private final CatalogServiceRepository services;
    private final Map<String, ScheduledTrigger> scheduledTriggers;
    private final Map<String, PolledTrigger> polledTriggers;

    public WorkflowActivationService(
            WorkflowRepository workflows,
            NodeRepository nodes,
            SubscriptionRepository subscriptions,
            CatalogServiceRepository services,
            ObjectProvider<ScheduledTrigger> scheduledTriggers,
            ObjectProvider<PolledTrigger> polledTriggers) {
        this.workflows = workflows;
        this.nodes = nodes;
        this.subscriptions = subscriptions;
        this.services = services;
        this.scheduledTriggers = scheduledTriggers
                .orderedStream()
                .collect(Collectors.toUnmodifiableMap(ScheduledTrigger::typeKey, Function.identity()));
        this.polledTriggers = polledTriggers
                .orderedStream()
                .collect(Collectors.toUnmodifiableMap(PolledTrigger::typeKey, Function.identity()));
    }

    @Transactional
    public Workflow enable(UUID ownerId, UUID workflowId) {
        Workflow workflow = ownedWorkflow(ownerId, workflowId);
        if (workflow.getCurrentVersionId() == null) {
            throw new WorkflowNotTriggerableException(
                    workflowId,
                    LocalizedMessage.of("error.workflow.reason.noVersion", "the workflow has no saved version"));
        }
        List<Node> definition = nodes.findByIdVersionId(workflow.getCurrentVersionId());
        ensureServicesAvailable(workflowId, definition);
        Node trigger = definition.stream()
                .filter(node -> node.getKind() == NodeKind.TRIGGER)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Saved workflow version has no trigger"));
        SubscriptionMode mode;
        Instant nextRunAt = null;
        if (MANUAL_TRIGGER.equals(trigger.getTypeKey())) {
            mode = SubscriptionMode.MANUAL;
        } else if (polledTriggers.containsKey(trigger.getTypeKey())) {
            requireValid(polledTriggers.get(trigger.getTypeKey()).validate(trigger.getConfig()));
            mode = SubscriptionMode.POLL;
            // The first poll comes soon: it only sets the position, from which the next polls find new events.
            nextRunAt = Instant.now();
        } else {
            ScheduledTrigger scheduled = scheduledTriggers.get(trigger.getTypeKey());
            if (scheduled == null) {
                throw new WorkflowNotTriggerableException(
                        workflowId,
                        LocalizedMessage.of(
                                "error.workflow.reason.actionNotAvailable", "its action is not available yet"));
            }
            requireValid(scheduled.validate(trigger.getConfig()));
            mode = SubscriptionMode.SCHEDULE;
            Instant now = Instant.now();
            nextRunAt = scheduled
                    .nextRun(trigger.getConfig(), now, now)
                    .orElseThrow(() -> new InvalidWorkflowDefinitionException(LocalizedMessage.of(
                            "error.workflow.noNextRun", "The schedule configuration does not produce a next run")));
        }

        SubscriptionMode selectedMode = mode;
        Subscription subscription = subscriptions
                .findByWorkflowId(workflowId)
                .orElseGet(() -> new Subscription(workflowId, trigger.getTypeKey(), selectedMode));
        subscription.setTriggerType(trigger.getTypeKey());
        subscription.setMode(mode);
        subscription.setState(Map.of());
        subscription.setNextRunAt(nextRunAt);
        subscriptions.save(subscription);

        workflow.setEnabled(true);
        return workflows.save(workflow);
    }

    @Transactional
    public Workflow disable(UUID ownerId, UUID workflowId) {
        Workflow workflow = ownedWorkflow(ownerId, workflowId);
        workflow.setEnabled(false);
        subscriptions.findByWorkflowId(workflowId).ifPresent(subscription -> subscription.setNextRunAt(null));
        return workflows.save(workflow);
    }

    private static void requireValid(List<LocalizedMessage> errors) {
        if (!errors.isEmpty()) {
            throw new InvalidWorkflowDefinitionException(errors);
        }
    }

    private Workflow ownedWorkflow(UUID ownerId, UUID workflowId) {
        return workflows
                .findByIdAndOwnerId(workflowId, ownerId)
                .orElseThrow(() -> new WorkflowNotFoundException(workflowId));
    }

    private void ensureServicesAvailable(UUID workflowId, List<Node> definition) {
        Set<String> serviceKeys = definition.stream()
                .map(Node::getTypeKey)
                .map(WorkflowActivationService::serviceKey)
                .collect(Collectors.toSet());
        Set<String> available = services.findAllById(serviceKeys).stream()
                .filter(service -> service.getDisabledAt() == null)
                .map(service -> service.getKey())
                .collect(Collectors.toSet());
        if (!available.containsAll(serviceKeys)) {
            throw new WorkflowNotTriggerableException(
                    workflowId,
                    LocalizedMessage.of(
                            "error.workflow.reason.serviceUnavailable", "it uses a disabled or unavailable service"));
        }
    }

    private static String serviceKey(String typeKey) {
        int dot = typeKey.indexOf('.');
        return dot < 0 ? typeKey : typeKey.substring(0, dot);
    }
}
