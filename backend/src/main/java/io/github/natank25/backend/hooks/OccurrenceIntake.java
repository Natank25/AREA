package io.github.natank25.backend.hooks;

import io.github.natank25.backend.auth.UserRepository;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import io.github.natank25.backend.execution.Execution;
import io.github.natank25.backend.execution.ExecutionRepository;
import io.github.natank25.backend.execution.Job;
import io.github.natank25.backend.execution.JobRepository;
import io.github.natank25.backend.workflow.Node;
import io.github.natank25.backend.workflow.NodeRepository;
import io.github.natank25.backend.workflow.Workflow;
import io.github.natank25.backend.workflow.WorkflowRepository;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * Turns a trigger event into queued work: records the occurrence, creates the execution of the
 * workflow's current version and queues its job, all in one transaction.
 */
@Service
public class OccurrenceIntake {

    private static final Logger LOG = LoggerFactory.getLogger(OccurrenceIntake.class);

    private static final JsonMapper JSON = JsonMapper.shared();

    private final SubscriptionRepository subscriptions;
    private final OccurrenceRepository occurrences;
    private final WorkflowRepository workflows;
    private final UserRepository users;
    private final NodeRepository nodes;
    private final CatalogServiceRepository services;
    private final ExecutionRepository executions;
    private final JobRepository jobs;

    public OccurrenceIntake(
            SubscriptionRepository subscriptions,
            OccurrenceRepository occurrences,
            WorkflowRepository workflows,
            UserRepository users,
            NodeRepository nodes,
            CatalogServiceRepository services,
            ExecutionRepository executions,
            JobRepository jobs) {
        this.subscriptions = subscriptions;
        this.occurrences = occurrences;
        this.workflows = workflows;
        this.users = users;
        this.nodes = nodes;
        this.services = services;
        this.executions = executions;
        this.jobs = jobs;
    }

    /**
     * Accepts an event for a subscription.
     *
     * @param externalEventId the event's id at its source, used to drop repeated deliveries (D9)
     * @return the new execution id, or empty when nothing was started: the event was already
     *     recorded, or the workflow, its owner or one of its services is disabled
     */
    @Transactional
    public Optional<UUID> accept(UUID subscriptionId, String externalEventId, Map<String, Object> payload) {
        Subscription subscription = subscriptions.findById(subscriptionId).orElse(null);
        if (subscription == null) {
            return Optional.empty();
        }
        Workflow workflow = workflows.findById(subscription.getWorkflowId()).orElse(null);
        if (workflow == null || !canStart(workflow)) {
            LOG.debug("Event {} ignored: workflow {} cannot start", externalEventId, subscription.getWorkflowId());
            return Optional.empty();
        }
        Optional<UUID> occurrenceId = occurrences.insertIfAbsent(
                subscriptionId, externalEventId, JSON.writeValueAsString(payload == null ? Map.of() : payload));
        if (occurrenceId.isEmpty()) {
            LOG.debug("Event {} already recorded for subscription {}", externalEventId, subscriptionId);
            return Optional.empty();
        }
        Execution execution = executions.save(new Execution(occurrenceId.get(), workflow.getCurrentVersionId()));
        jobs.save(new Job(execution.getId()));
        return Optional.of(execution.getId());
    }

    /** True when the workflow is enabled, has a version, and neither its owner nor a service it uses is disabled. */
    public boolean canStart(Workflow workflow) {
        if (!workflow.isEnabled() || workflow.getCurrentVersionId() == null) {
            return false;
        }
        boolean ownerActive = users.findById(workflow.getOwnerId())
                .map(owner -> owner.getDisabledAt() == null)
                .orElse(false);
        if (!ownerActive) {
            return false;
        }
        Set<String> serviceKeys = nodes.findByIdVersionId(workflow.getCurrentVersionId()).stream()
                .map(Node::getTypeKey)
                .map(OccurrenceIntake::serviceKey)
                .collect(Collectors.toSet());
        return services.findAllById(serviceKeys).stream().allMatch(service -> service.getDisabledAt() == null);
    }

    /** The service of a {@code type_key}: the part before the first dot, such as {@code google}. */
    static String serviceKey(String typeKey) {
        int dot = typeKey.indexOf('.');
        return dot < 0 ? typeKey : typeKey.substring(0, dot);
    }
}
