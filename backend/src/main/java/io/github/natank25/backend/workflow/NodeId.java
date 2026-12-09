package io.github.natank25.backend.workflow;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.Objects;
import java.util.UUID;

/** Key of a node: its version and its key inside that version. */
@Embeddable
public class NodeId {

    @Column(nullable = false)
    private UUID versionId;

    @Column(nullable = false)
    private String nodeKey;

    protected NodeId() {}

    public NodeId(UUID versionId, String nodeKey) {
        this.versionId = versionId;
        this.nodeKey = nodeKey;
    }

    public UUID getVersionId() {
        return versionId;
    }

    public String getNodeKey() {
        return nodeKey;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof NodeId that
                && Objects.equals(versionId, that.versionId)
                && Objects.equals(nodeKey, that.nodeKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(versionId, nodeKey);
    }
}
