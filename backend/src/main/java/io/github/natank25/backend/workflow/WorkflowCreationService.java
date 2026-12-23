package io.github.natank25.backend.workflow;

import io.github.natank25.backend.catalog.CatalogDefinitionRegistry;
import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.ParameterDefinition;
import io.github.natank25.backend.connectors.PublishedKeys;
import io.github.natank25.backend.connectors.ScheduledTrigger;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
public class WorkflowCreationService {

    private final WorkflowRepository workflows;
    private final WorkflowVersionRepository versions;
    private final NodeRepository nodes;
    private final CatalogDefinitionRegistry catalog;
    private final Map<String, ScheduledTrigger> scheduledTriggers;

    public WorkflowCreationService(
            WorkflowRepository workflows,
            WorkflowVersionRepository versions,
            NodeRepository nodes,
            CatalogDefinitionRegistry catalog,
            ObjectProvider<ScheduledTrigger> scheduledTriggers) {
        this.workflows = workflows;
        this.versions = versions;
        this.nodes = nodes;
        this.catalog = catalog;
        this.scheduledTriggers = scheduledTriggers
                .orderedStream()
                .collect(Collectors.toUnmodifiableMap(ScheduledTrigger::typeKey, Function.identity()));
    }

    @Transactional
    public Workflow create(UUID ownerId, String name, List<NodeDefinition> definition) {
        requireValid(definition);

        Workflow workflow = workflows.save(new Workflow(ownerId, name));
        WorkflowVersion version = versions.save(new WorkflowVersion(workflow.getId(), 1));
        saveNodes(version.getId(), definition);
        workflow.setCurrentVersionId(version.getId());
        return workflows.save(workflow);
    }

    @Transactional(readOnly = true)
    public List<WorkflowSummary> list(UUID ownerId) {
        List<Workflow> owned = workflows.findAllByOwnerIdOrderByUpdatedAtDesc(ownerId);
        Map<UUID, Integer> versionNumbers = versionNumbers(owned);
        return owned.stream()
                .map(workflow ->
                        new WorkflowSummary(workflow, versionNumbers.getOrDefault(workflow.getCurrentVersionId(), 0)))
                .toList();
    }

    @Transactional(readOnly = true)
    public WorkflowDefinition read(UUID ownerId, UUID workflowId) {
        Workflow workflow = ownedWorkflow(ownerId, workflowId);
        WorkflowVersion version = currentVersion(workflow);
        return new WorkflowDefinition(workflow, version.getVersion(), readNodes(version.getId()));
    }

    @Transactional
    public WorkflowDefinition update(UUID ownerId, UUID workflowId, String name, List<NodeDefinition> definition) {
        requireValid(definition);
        Workflow workflow = ownedWorkflow(ownerId, workflowId);
        int nextVersion = currentVersion(workflow).getVersion() + 1;
        WorkflowVersion version = versions.save(new WorkflowVersion(workflow.getId(), nextVersion));
        saveNodes(version.getId(), definition);
        workflow.setName(name);
        workflow.setCurrentVersionId(version.getId());
        workflows.save(workflow);
        return new WorkflowDefinition(workflow, nextVersion, readNodes(version.getId()));
    }

    public List<String> validate(List<NodeDefinition> definition) {
        try {
            validateDefinition(definition);
            validateNodes(definition);
            return List.of();
        } catch (InvalidWorkflowDefinitionException exception) {
            return List.of(exception.getMessage());
        }
    }

    @Transactional
    public void delete(UUID ownerId, UUID workflowId) {
        workflows.delete(ownedWorkflow(ownerId, workflowId));
    }

    private Workflow ownedWorkflow(UUID ownerId, UUID workflowId) {
        return workflows
                .findByIdAndOwnerId(workflowId, ownerId)
                .orElseThrow(() -> new WorkflowNotFoundException(workflowId));
    }

    private WorkflowVersion currentVersion(Workflow workflow) {
        UUID versionId = workflow.getCurrentVersionId();
        if (versionId == null) {
            throw new IllegalStateException("Workflow has no current version: " + workflow.getId());
        }
        return versions.findById(versionId)
                .orElseThrow(() -> new IllegalStateException("Workflow current version does not exist: " + versionId));
    }

    private Map<UUID, Integer> versionNumbers(List<Workflow> owned) {
        List<UUID> versionIds = owned.stream()
                .map(Workflow::getCurrentVersionId)
                .filter(java.util.Objects::nonNull)
                .toList();
        return versions.findAllById(versionIds).stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(
                        WorkflowVersion::getId, WorkflowVersion::getVersion));
    }

    private List<NodeDefinition> readNodes(UUID versionId) {
        return nodes.findByIdVersionId(versionId).stream()
                .map(node -> new NodeDefinition(
                        node.getId().getNodeKey(),
                        node.getKind(),
                        node.getTypeKey(),
                        node.getConfig(),
                        node.getNextNodeKey(),
                        node.getTrueNodeKey(),
                        node.getFalseNodeKey()))
                .sorted(java.util.Comparator.comparing(NodeDefinition::key))
                .toList();
    }

    private void saveNodes(UUID versionId, List<NodeDefinition> definition) {
        nodes.saveAll(definition.stream()
                .map(node -> node.kind() == NodeKind.CONDITION
                        ? Node.condition(
                                new NodeId(versionId, node.key()),
                                node.typeKey(),
                                node.config(),
                                node.trueNodeKey(),
                                node.falseNodeKey())
                        : Node.step(
                                new NodeId(versionId, node.key()),
                                node.kind(),
                                node.typeKey(),
                                node.config(),
                                node.nextNodeKey()))
                .toList());
    }

    private void requireValid(List<NodeDefinition> definition) {
        List<String> errors = validate(definition);
        if (!errors.isEmpty()) {
            throw invalid(errors.getFirst());
        }
    }

    private static void validateDefinition(List<NodeDefinition> definition) {
        Map<String, NodeDefinition> byKey = new HashMap<>();
        NodeDefinition trigger = null;
        int reactions = 0;
        int conditions = 0;

        for (NodeDefinition node : definition) {
            if (byKey.putIfAbsent(node.key(), node) != null) {
                throw invalid("Node keys must be unique");
            }
            switch (node.kind()) {
                case TRIGGER -> {
                    if (trigger != null) {
                        throw invalid("A workflow must have exactly one action");
                    }
                    trigger = node;
                }
                case CONDITION -> conditions++;
                case REACTION -> reactions++;
            }
            if (node.kind() == NodeKind.CONDITION) {
                if (node.nextNodeKey() != null) {
                    throw invalid("A condition must use trueNodeKey and falseNodeKey, not nextNodeKey");
                }
            } else if (node.trueNodeKey() != null || node.falseNodeKey() != null) {
                throw invalid("Only a condition may use trueNodeKey or falseNodeKey");
            }
        }

        if (trigger == null) {
            throw invalid("A workflow must have exactly one action");
        }
        if (reactions == 0) {
            throw invalid("A workflow must have at least one reaction");
        }
        if (conditions > 1) {
            throw invalid("A workflow may have at most one condition");
        }

        Map<String, Integer> incomingEdges = new HashMap<>();
        for (NodeDefinition node : definition) {
            for (String successor : successors(node)) {
                if (!byKey.containsKey(successor)) {
                    throw invalid("Node " + node.key() + " points to unknown node " + successor);
                }
                int incoming = incomingEdges.merge(successor, 1, Integer::sum);
                if (incoming > 1) {
                    throw invalid("Workflow branches must not merge");
                }
            }
        }
        if (incomingEdges.containsKey(trigger.key())) {
            throw invalid("The action must be the start of the workflow");
        }

        Set<String> visited = new HashSet<>();
        ArrayDeque<String> pending = new ArrayDeque<>();
        pending.add(trigger.key());
        while (!pending.isEmpty()) {
            String key = pending.removeFirst();
            if (!visited.add(key)) {
                throw invalid("Workflow paths must not contain cycles");
            }
            successors(byKey.get(key)).forEach(pending::addLast);
        }
        if (visited.size() != definition.size()) {
            throw invalid("Every node must be reachable from the action");
        }
    }

    /**
     * Checks each node against the catalogue: its type exists for its kind, its config has every required
     * parameter, no unknown one and values of the declared type, and its references read only nodes that run
     * before it, and only keys that these nodes publish (see {@link PublishedKeys}). Runs after {@link
     * #validateDefinition}, so the nodes form a tree from the action.
     */
    private void validateNodes(List<NodeDefinition> definition) {
        Map<String, String> parents = new HashMap<>();
        for (NodeDefinition node : definition) {
            successors(node).forEach(successor -> parents.put(successor, node.key()));
        }
        // The keys that each node publishes. Empty: the node can publish any key.
        Map<String, Optional<Set<String>>> published = new HashMap<>();
        for (NodeDefinition node : definition) {
            CapabilityDefinition capability = capability(node)
                    .orElseThrow(() -> invalid("Node " + node.key() + " uses unknown " + kindName(node.kind())
                            + " type " + node.typeKey()));
            Map<String, Object> config = node.config() == null ? Map.of() : node.config();
            validateConfig(node.key(), capability, config);
            List<String> unknownKeys = PublishedKeys.unknown(capability, config);
            if (!unknownKeys.isEmpty()) {
                throw invalid("Node " + node.key() + " declares " + String.join(", ", unknownKeys) + ", which "
                        + node.typeKey() + " does not publish");
            }
            published.put(node.key(), PublishedKeys.of(capability, config));
        }
        for (NodeDefinition node : definition) {
            Map<String, Object> config = node.config() == null ? Map.of() : node.config();
            if (node.kind() == NodeKind.TRIGGER && scheduledTriggers.containsKey(node.typeKey())) {
                List<String> errors = scheduledTriggers.get(node.typeKey()).validate(config);
                if (!errors.isEmpty()) {
                    throw invalid("Node " + node.key() + ": " + String.join("; ", errors));
                }
            }
            Set<String> earlier = ancestors(node.key(), parents);
            for (String referenced : References.nodeKeys(config)) {
                if (!earlier.contains(referenced)) {
                    throw invalid("Node " + node.key() + " references " + referenced
                            + ", which is not a node that runs before it");
                }
            }
            for (String path : References.paths(config)) {
                String[] parts = path.split("\\.");
                Optional<Set<String>> keys = published.get(parts[0]);
                if (parts.length > 1 && keys.isPresent() && !keys.get().contains(parts[1])) {
                    throw invalid("Node " + node.key() + " references " + parts[0] + "." + parts[1] + ", but "
                            + parts[0] + " does not publish " + parts[1]);
                }
            }
        }
    }

    private Optional<CapabilityDefinition> capability(NodeDefinition node) {
        return switch (node.kind()) {
            case TRIGGER -> catalog.action(node.typeKey());
            case REACTION -> catalog.reaction(node.typeKey());
            case CONDITION -> catalog.condition(node.typeKey());
        };
    }

    private static void validateConfig(String nodeKey, CapabilityDefinition capability, Map<String, Object> config) {
        Map<String, ParameterDefinition> parameters = capability.parameters().stream()
                .collect(Collectors.toMap(ParameterDefinition::key, Function.identity()));
        for (String key : config.keySet()) {
            if (!parameters.containsKey(key)) {
                throw invalid("Node " + nodeKey + ": unknown parameter " + key + " for " + capability.key());
            }
        }
        for (ParameterDefinition parameter : capability.parameters()) {
            Object value = config.get(parameter.key());
            if (value == null) {
                if (parameter.required()) {
                    throw invalid("Node " + nodeKey + ": parameter " + parameter.key() + " is required");
                }
                continue;
            }
            if (!hasType(value, parameter.type())) {
                throw invalid("Node " + nodeKey + ": parameter " + parameter.key() + " must be a " + parameter.type());
            }
            if (parameter.required() && value instanceof String text && text.isBlank()) {
                throw invalid("Node " + nodeKey + ": parameter " + parameter.key() + " must not be blank");
            }
        }
    }

    /** A value matches its declared type, or is a single reference, which takes the type of what it reads. */
    private static boolean hasType(Object value, String type) {
        return switch (type) {
            case "string" -> value instanceof String;
            case "boolean" ->
                value instanceof Boolean || (value instanceof String text && References.isSingleReference(text));
            default -> true;
        };
    }

    /** The nodes that always run before {@code key}: its path from the action, itself excluded. */
    private static Set<String> ancestors(String key, Map<String, String> parents) {
        Set<String> ancestors = new HashSet<>();
        for (String parent = parents.get(key); parent != null; parent = parents.get(parent)) {
            ancestors.add(parent);
        }
        return ancestors;
    }

    private static String kindName(NodeKind kind) {
        return switch (kind) {
            case TRIGGER -> "action";
            case CONDITION -> "condition";
            case REACTION -> "reaction";
        };
    }

    private static List<String> successors(NodeDefinition node) {
        if (node.kind() == NodeKind.CONDITION) {
            return java.util.stream.Stream.of(node.trueNodeKey(), node.falseNodeKey())
                    .filter(java.util.Objects::nonNull)
                    .toList();
        }
        return node.nextNodeKey() == null ? List.of() : List.of(node.nextNodeKey());
    }

    private static InvalidWorkflowDefinitionException invalid(String message) {
        return new InvalidWorkflowDefinitionException(message);
    }

    public record NodeDefinition(
            String key,
            NodeKind kind,
            String typeKey,
            Map<String, Object> config,
            String nextNodeKey,
            String trueNodeKey,
            String falseNodeKey) {}

    public record WorkflowSummary(Workflow workflow, int version) {}

    public record WorkflowDefinition(Workflow workflow, int version, List<NodeDefinition> nodes) {}
}
