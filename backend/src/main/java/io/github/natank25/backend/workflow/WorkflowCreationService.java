package io.github.natank25.backend.workflow;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("api")
public class WorkflowCreationService {

    private final WorkflowRepository workflows;
    private final WorkflowVersionRepository versions;
    private final NodeRepository nodes;

    public WorkflowCreationService(
            WorkflowRepository workflows, WorkflowVersionRepository versions, NodeRepository nodes) {
        this.workflows = workflows;
        this.versions = versions;
        this.nodes = nodes;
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
                        throw invalid("A workflow must have exactly one trigger");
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
            throw invalid("A workflow must have exactly one trigger");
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
            throw invalid("The trigger must be the start of the workflow");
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
            throw invalid("Every node must be reachable from the trigger");
        }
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
