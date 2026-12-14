package io.github.natank25.backend.workflow;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.HashMap;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A node of a workflow version. Successors are node keys of the same version; a {@code null}
 * successor ends the path (D8). Only a condition uses the true/false successors. Never changed
 * after its version is saved.
 */
@Entity
@Table(schema = "workflow", name = "nodes")
public class Node {

    @EmbeddedId
    private NodeId id;

    @Column(nullable = false, updatable = false)
    private NodeKind kind;

    @Column(nullable = false, updatable = false)
    private String typeKey;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, updatable = false)
    private Map<String, Object> config = new HashMap<>();

    @Column(updatable = false)
    private String nextNodeKey;

    @Column(updatable = false)
    private String trueNodeKey;

    @Column(updatable = false)
    private String falseNodeKey;

    protected Node() {}

    private Node(NodeId id, NodeKind kind, String typeKey, Map<String, Object> config) {
        this.id = id;
        this.kind = kind;
        this.typeKey = typeKey;
        this.config = config;
    }

    /** A trigger or a reaction, followed by {@code next} ({@code null} ends the path). */
    public static Node step(NodeId id, NodeKind kind, String typeKey, Map<String, Object> config, String next) {
        if (kind == NodeKind.CONDITION) {
            throw new IllegalArgumentException("Use Node.condition for a condition node");
        }
        Node node = new Node(id, kind, typeKey, config);
        node.nextNodeKey = next;
        return node;
    }

    /** A condition, with one successor per branch ({@code null} for an empty branch). */
    public static Node condition(
            NodeId id, String typeKey, Map<String, Object> config, String whenTrue, String whenFalse) {
        Node node = new Node(id, NodeKind.CONDITION, typeKey, config);
        node.trueNodeKey = whenTrue;
        node.falseNodeKey = whenFalse;
        return node;
    }

    public NodeId getId() {
        return id;
    }

    public NodeKind getKind() {
        return kind;
    }

    public String getTypeKey() {
        return typeKey;
    }

    public Map<String, Object> getConfig() {
        return config;
    }

    public String getNextNodeKey() {
        return nextNodeKey;
    }

    public String getTrueNodeKey() {
        return trueNodeKey;
    }

    public String getFalseNodeKey() {
        return falseNodeKey;
    }
}
