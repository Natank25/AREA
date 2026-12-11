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
        validate(definition);

        Workflow workflow = workflows.save(new Workflow(ownerId, name));
        WorkflowVersion version = versions.save(new WorkflowVersion(workflow.getId(), 1));
        UUID versionId = version.getId();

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

        workflow.setCurrentVersionId(versionId);
        return workflows.save(workflow);
    }

    private static void validate(List<NodeDefinition> definition) {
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
}
