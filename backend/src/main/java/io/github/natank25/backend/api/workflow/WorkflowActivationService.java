package io.github.natank25.backend.api.workflow;

import io.github.natank25.backend.catalog.CatalogService;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import io.github.natank25.backend.connections.ConnectionStatus;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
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
    private final ServiceConnectionRepository connections;
    private final Map<String, ScheduledTrigger> scheduledTriggers;

    public WorkflowActivationService(
            WorkflowRepository workflows,
            NodeRepository nodes,
            SubscriptionRepository subscriptions,
            CatalogServiceRepository services,
            ServiceConnectionRepository connections,
            ObjectProvider<ScheduledTrigger> scheduledTriggers) {
        this.workflows = workflows;
        this.nodes = nodes;
        this.subscriptions = subscriptions;
        this.services = services;
        this.connections = connections;
        this.scheduledTriggers = scheduledTriggers
                .orderedStream()
                .collect(Collectors.toUnmodifiableMap(ScheduledTrigger::typeKey, Function.identity()));
    }

    @Transactional
    public Workflow enable(UUID ownerId, UUID workflowId) {
        Workflow workflow = ownedWorkflow(ownerId, workflowId);
        if (workflow.getCurrentVersionId() == null) {
            throw new WorkflowNotTriggerableException(workflowId, "the workflow has no saved version");
        }
        List<Node> definition = nodes.findByIdVersionId(workflow.getCurrentVersionId());
        ensureServicesAvailable(ownerId, workflowId, definition);
        Node trigger = definition.stream()
                .filter(node -> node.getKind() == NodeKind.TRIGGER)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Saved workflow version has no trigger"));
        SubscriptionMode mode;
        Instant nextRunAt = null;
        if (MANUAL_TRIGGER.equals(trigger.getTypeKey())) {
            mode = SubscriptionMode.MANUAL;
        } else {
            ScheduledTrigger scheduled = scheduledTriggers.get(trigger.getTypeKey());
            if (scheduled == null) {
                throw new WorkflowNotTriggerableException(workflowId, "its action is not available yet");
            }
            List<String> errors = scheduled.validate(trigger.getConfig());
            if (!errors.isEmpty()) {
                throw new InvalidWorkflowDefinitionException(String.join("; ", errors));
            }
            mode = SubscriptionMode.SCHEDULE;
            Instant now = Instant.now();
            nextRunAt = scheduled
                    .nextRun(trigger.getConfig(), now, now)
                    .orElseThrow(() -> new InvalidWorkflowDefinitionException(
                            "The schedule configuration does not produce a next run"));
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

    private Workflow ownedWorkflow(UUID ownerId, UUID workflowId) {
        return workflows
                .findByIdAndOwnerId(workflowId, ownerId)
                .orElseThrow(() -> new WorkflowNotFoundException(workflowId));
    }

    /**
     * Refuses to enable a workflow that uses a disabled or unknown service, or a service that needs OAuth
     * while the owner has no active connection to it: every run would fail.
     */
    private void ensureServicesAvailable(UUID ownerId, UUID workflowId, List<Node> definition) {
        Set<String> serviceKeys = definition.stream()
                .map(Node::getTypeKey)
                .map(WorkflowActivationService::serviceKey)
                .collect(Collectors.toSet());
        List<CatalogService> available = services.findAllById(serviceKeys).stream()
                .filter(service -> service.getDisabledAt() == null)
                .toList();
        if (available.size() != serviceKeys.size()) {
            throw new WorkflowNotTriggerableException(workflowId, "it uses a disabled or unavailable service");
        }
        for (CatalogService service : available) {
            if (service.isRequiresOauth() && !isConnected(ownerId, service.getKey())) {
                throw new WorkflowNotTriggerableException(
                        workflowId, "connect the " + service.getKey() + " service before enabling it");
            }
        }
    }

    private boolean isConnected(UUID ownerId, String serviceKey) {
        return connections
                .findByUserIdAndServiceKey(ownerId, serviceKey)
                .filter(connection -> connection.getStatus() == ConnectionStatus.ACTIVE)
                .isPresent();
    }

    private static String serviceKey(String typeKey) {
        int dot = typeKey.indexOf('.');
        return dot < 0 ? typeKey : typeKey.substring(0, dot);
    }
}
