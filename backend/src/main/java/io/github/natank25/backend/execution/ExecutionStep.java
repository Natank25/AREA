package io.github.natank25.backend.execution;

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

/** Result of one node in an execution. */
@Entity
@Table(schema = "execution", name = "execution_steps")
public class ExecutionStep {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID executionId;

    @Column(nullable = false, updatable = false)
    private String nodeKey;

    @Column(nullable = false, updatable = false)
    private int attempt;

    @Column(nullable = false)
    private StepStatus status = StepStatus.RUNNING;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> input;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, Object> output;

    private Boolean conditionResult;

    private String error;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant startedAt;

    private Instant finishedAt;

    protected ExecutionStep() {}

    public ExecutionStep(UUID executionId, String nodeKey, int attempt) {
        this.executionId = executionId;
        this.nodeKey = nodeKey;
        this.attempt = attempt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getExecutionId() {
        return executionId;
    }

    public String getNodeKey() {
        return nodeKey;
    }

    public int getAttempt() {
        return attempt;
    }

    public StepStatus getStatus() {
        return status;
    }

    public void setStatus(StepStatus status) {
        this.status = status;
    }

    public Map<String, Object> getInput() {
        return input;
    }

    public void setInput(Map<String, Object> input) {
        this.input = input;
    }

    public Map<String, Object> getOutput() {
        return output;
    }

    public void setOutput(Map<String, Object> output) {
        this.output = output;
    }

    public Boolean getConditionResult() {
        return conditionResult;
    }

    public void setConditionResult(Boolean conditionResult) {
        this.conditionResult = conditionResult;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(Instant finishedAt) {
        this.finishedAt = finishedAt;
    }
}
