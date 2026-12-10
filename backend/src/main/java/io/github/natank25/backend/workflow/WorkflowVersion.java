package io.github.natank25.backend.workflow;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A saved version of a workflow. Never changed after it is saved. */
@Entity
@Table(schema = "workflow", name = "workflow_versions")
public class WorkflowVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID workflowId;

    @Column(nullable = false, updatable = false)
    private int version;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, updatable = false)
    private Map<String, Object> settings = Map.of();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected WorkflowVersion() {}

    public WorkflowVersion(UUID workflowId, int version) {
        this.workflowId = workflowId;
        this.version = version;
    }

    public WorkflowVersion(UUID workflowId, int version, WorkflowSettings settings) {
        this(workflowId, version);
        this.settings = settings.toJson();
    }

    public UUID getId() {
        return id;
    }

    public UUID getWorkflowId() {
        return workflowId;
    }

    public int getVersion() {
        return version;
    }

    /** The settings saved with this version. Missing fields use the server defaults. */
    public WorkflowSettings getSettings() {
        return WorkflowSettings.fromJson(settings);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
