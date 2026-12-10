package io.github.natank25.backend.workflow;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

/**
 * A saved version of a workflow. Never changed after it is saved.
 *
 * <p>Settings left {@code null} are not inserted, so the database fills in its defaults, and they are
 * read back after the insert.
 */
@Entity
@DynamicInsert
@Table(schema = "workflow", name = "workflow_versions")
public class WorkflowVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID workflowId;

    @Column(nullable = false, updatable = false)
    private int version;

    @Generated(event = EventType.INSERT, writable = true)
    @JdbcTypeCode(SqlTypes.INTERVAL_SECOND)
    @Column(nullable = false, updatable = false)
    private Duration stepTimeout;

    @Generated(event = EventType.INSERT, writable = true)
    @JdbcTypeCode(SqlTypes.INTERVAL_SECOND)
    @Column(nullable = false, updatable = false)
    private Duration lease;

    @Generated(event = EventType.INSERT, writable = true)
    @JdbcTypeCode(SqlTypes.INTERVAL_SECOND)
    @Column(nullable = false, updatable = false)
    private Duration retryBackoff;

    @Generated(event = EventType.INSERT, writable = true)
    @Column(nullable = false, updatable = false)
    private Integer maxAttempts;

    @Generated(event = EventType.INSERT, writable = true)
    @JdbcTypeCode(SqlTypes.INTERVAL_SECOND)
    @Column(nullable = false, updatable = false)
    private Duration scheduleInterval;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected WorkflowVersion() {}

    /** A version with the default settings. */
    public WorkflowVersion(UUID workflowId, int version) {
        this(workflowId, version, WorkflowSettings.DEFAULTS);
    }

    /** A version with the given settings; {@code null} fields take the database defaults. */
    public WorkflowVersion(UUID workflowId, int version, WorkflowSettings settings) {
        this.workflowId = workflowId;
        this.version = version;
        this.stepTimeout = settings.stepTimeout();
        this.lease = settings.lease();
        this.retryBackoff = settings.retryBackoff();
        this.maxAttempts = settings.maxAttempts();
        this.scheduleInterval = settings.scheduleInterval();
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

    /** The settings of this version. Every field is set once the version is saved. */
    public WorkflowSettings getSettings() {
        return new WorkflowSettings(stepTimeout, lease, retryBackoff, maxAttempts, scheduleInterval);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
