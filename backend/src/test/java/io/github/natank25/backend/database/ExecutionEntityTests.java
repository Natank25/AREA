package io.github.natank25.backend.database;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.admin.AuditEvent;
import io.github.natank25.backend.admin.AuditEventRepository;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.auth.UserRepository;
import io.github.natank25.backend.execution.Execution;
import io.github.natank25.backend.execution.ExecutionRepository;
import io.github.natank25.backend.execution.ExecutionStatus;
import io.github.natank25.backend.execution.ExecutionStep;
import io.github.natank25.backend.execution.ExecutionStepRepository;
import io.github.natank25.backend.execution.Job;
import io.github.natank25.backend.execution.JobRepository;
import io.github.natank25.backend.execution.JobStatus;
import io.github.natank25.backend.hooks.Occurrence;
import io.github.natank25.backend.hooks.OccurrenceRepository;
import io.github.natank25.backend.hooks.Subscription;
import io.github.natank25.backend.hooks.SubscriptionMode;
import io.github.natank25.backend.hooks.SubscriptionRepository;
import io.github.natank25.backend.workflow.Node;
import io.github.natank25.backend.workflow.NodeId;
import io.github.natank25.backend.workflow.NodeKind;
import io.github.natank25.backend.workflow.NodeRepository;
import io.github.natank25.backend.workflow.Workflow;
import io.github.natank25.backend.workflow.WorkflowRepository;
import io.github.natank25.backend.workflow.WorkflowVersion;
import io.github.natank25.backend.workflow.WorkflowVersionRepository;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Saves and reloads the hooks, execution and admin entities, so a mapping that does not match the schema fails here. */
class ExecutionEntityTests extends DatabaseTest {

    @Autowired
    private UserRepository users;

    @Autowired
    private WorkflowRepository workflows;

    @Autowired
    private WorkflowVersionRepository versions;

    @Autowired
    private NodeRepository nodes;

    @Autowired
    private SubscriptionRepository subscriptions;

    @Autowired
    private OccurrenceRepository occurrences;

    @Autowired
    private ExecutionRepository executions;

    @Autowired
    private ExecutionStepRepository steps;

    @Autowired
    private JobRepository jobs;

    @Autowired
    private AuditEventRepository auditEvents;

    @Test
    void occurrenceExecutionStepAndJobRoundTrip() {
        UUID userId = users.save(new User("runner")).getId();
        UUID workflowId = workflows.save(new Workflow(userId, "Manual")).getId();
        UUID versionId = versions.save(new WorkflowVersion(workflowId, 1)).getId();
        nodes.save(Node.step(new NodeId(versionId, "trigger"), NodeKind.TRIGGER, "area.manual", Map.of(), null));
        UUID subscriptionId = subscriptions
                .save(new Subscription(workflowId, "area.manual", SubscriptionMode.MANUAL))
                .getId();
        UUID occurrenceId = occurrences
                .save(new Occurrence(subscriptionId, "click-1", Map.of("text", "hello")))
                .getId();
        UUID executionId =
                executions.save(new Execution(occurrenceId, versionId)).getId();
        ExecutionStep step = new ExecutionStep(executionId, "trigger", 1);
        step.setOutput(Map.of("text", "hello"));
        step.setConditionResult(false);
        steps.save(step);
        jobs.save(new Job(executionId));
        reload();

        assertThat(subscriptions.findById(subscriptionId).orElseThrow().getMode())
                .isEqualTo(SubscriptionMode.MANUAL);
        assertThat(occurrences.findById(occurrenceId).orElseThrow().getPayload())
                .containsEntry("text", "hello");
        assertThat(executions.findById(executionId).orElseThrow().getStatus()).isEqualTo(ExecutionStatus.QUEUED);
        assertThat(steps.findAll())
                .filteredOn(s -> s.getExecutionId().equals(executionId))
                .singleElement()
                .satisfies(s -> {
                    assertThat(s.getOutput()).containsEntry("text", "hello");
                    assertThat(s.getConditionResult()).isFalse();
                });
        assertThat(jobs.findAll())
                .filteredOn(j -> j.getExecutionId().equals(executionId))
                .singleElement()
                .extracting(Job::getStatus)
                .isEqualTo(JobStatus.PENDING);
    }

    @Test
    void auditEventRoundTrips() {
        UUID id = auditEvents
                .save(new AuditEvent(null, "user.disable", "user", "42", Map.of("reason", "spam")))
                .getId();
        reload();

        AuditEvent loaded = auditEvents.findById(id).orElseThrow();
        assertThat(loaded.getDetails()).containsEntry("reason", "spam");
        assertThat(loaded.getTargetId()).isEqualTo("42");
        assertThat(loaded.getCreatedAt()).isNotNull();
    }
}
