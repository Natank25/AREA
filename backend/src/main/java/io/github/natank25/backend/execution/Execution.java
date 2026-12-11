package io.github.natank25.backend.execution;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

/** One run of a workflow version, for one occurrence. */
@Entity
@Table(schema = "execution", name = "executions")
public class Execution {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID occurrenceId;

    @Column(nullable = false, updatable = false)
    private UUID workflowVersionId;

    @Column(nullable = false)
    private ExecutionStatus status = ExecutionStatus.QUEUED;

    private String error;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant startedAt;

    private Instant finishedAt;

    /**
     * Optimistic lock: saving an execution read before another writer changed it fails instead of
     * overwriting that change. The worker also checks that it still holds the job before it writes
     * (see {@link JobQueue#whileHolding}); this covers writers that hold no job. A request that
     * cancels an execution should rely on it: set {@code CANCELLED} on the execution it read, and
     * whichever of the cancel and the worker's last write comes second gets a conflict instead of
     * overwriting the other.
     */
    @Version
    private long version;

    protected Execution() {}

    public Execution(UUID occurrenceId, UUID workflowVersionId) {
        this.occurrenceId = occurrenceId;
        this.workflowVersionId = workflowVersionId;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOccurrenceId() {
        return occurrenceId;
    }

    public UUID getWorkflowVersionId() {
        return workflowVersionId;
    }

    public ExecutionStatus getStatus() {
        return status;
    }

    public void setStatus(ExecutionStatus status) {
        this.status = status;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(Instant finishedAt) {
        this.finishedAt = finishedAt;
    }
}
