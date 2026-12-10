package io.github.natank25.backend.database;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.auth.UserRepository;
import io.github.natank25.backend.workflow.Node;
import io.github.natank25.backend.workflow.NodeId;
import io.github.natank25.backend.workflow.NodeKind;
import io.github.natank25.backend.workflow.NodeRepository;
import io.github.natank25.backend.workflow.Template;
import io.github.natank25.backend.workflow.TemplateRepository;
import io.github.natank25.backend.workflow.Workflow;
import io.github.natank25.backend.workflow.WorkflowRepository;
import io.github.natank25.backend.workflow.WorkflowSettings;
import io.github.natank25.backend.workflow.WorkflowVersion;
import io.github.natank25.backend.workflow.WorkflowVersionRepository;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Saves and reloads the workflow entities, so a mapping that does not match the schema fails here. */
class WorkflowEntityTests extends DatabaseTest {

    @Autowired
    private UserRepository users;

    @Autowired
    private WorkflowRepository workflows;

    @Autowired
    private WorkflowVersionRepository versions;

    @Autowired
    private NodeRepository nodes;

    @Autowired
    private TemplateRepository templates;

    @Test
    void workflowVersionAndNodesRoundTrip() {
        UUID userId = users.save(new User("builder")).getId();
        Workflow workflow = workflows.save(new Workflow(userId, "Urgent mail"));
        WorkflowVersion version = versions.save(new WorkflowVersion(workflow.getId(), 1));
        UUID versionId = version.getId();
        nodes.saveAll(List.of(
                Node.step(
                        new NodeId(versionId, "trigger"), NodeKind.TRIGGER, "google.mail_received", Map.of(), "check"),
                Node.condition(
                        new NodeId(versionId, "check"),
                        "area.contains",
                        Map.of("field", "{{ trigger.subject }}", "value", "urgent"),
                        "notify",
                        null),
                Node.step(new NodeId(versionId, "notify"), NodeKind.REACTION, "area.notify", Map.of(), null)));
        workflow.setCurrentVersionId(versionId);
        workflow.setEnabled(true);
        templates.save(new Template(userId, "Digest", Map.of("nodes", List.of())));
        reload();

        Node condition = nodes.findById(new NodeId(versionId, "check")).orElseThrow();
        assertThat(condition.getKind()).isEqualTo(NodeKind.CONDITION);
        assertThat(condition.getConfig()).containsEntry("value", "urgent");
        assertThat(condition.getTrueNodeKey()).isEqualTo("notify");
        assertThat(condition.getFalseNodeKey()).isNull();
        assertThat(nodes.findByIdVersionId(versionId)).hasSize(3);
        assertThat(workflows.findById(workflow.getId()).orElseThrow().getCurrentVersionId())
                .isEqualTo(versionId);
        assertThat(templates.findAll()).extracting(Template::getName).contains("Digest");
    }

    @Test
    void versionSettingsRoundTripAndMissingOnesTakeTheDatabaseDefaults() {
        UUID userId = users.save(new User("settings")).getId();
        Workflow workflow = workflows.save(new Workflow(userId, "Digest"));
        WorkflowSettings settings = new WorkflowSettings(Duration.ofSeconds(10), null, null, 5, Duration.ofDays(1));
        UUID versionId = versions.save(new WorkflowVersion(workflow.getId(), 1, settings))
                .getId();
        UUID plainId = versions.save(new WorkflowVersion(workflow.getId(), 2)).getId();
        nodes.save(Node.step(new NodeId(versionId, "trigger"), NodeKind.TRIGGER, "area.manual", Map.of(), null));
        nodes.save(Node.step(new NodeId(plainId, "trigger"), NodeKind.TRIGGER, "area.manual", Map.of(), null));
        reload();

        assertThat(versions.findById(versionId).orElseThrow().getSettings())
                .isEqualTo(new WorkflowSettings(
                        Duration.ofSeconds(10), Duration.ofMinutes(2), Duration.ofSeconds(30), 5, Duration.ofDays(1)));
        assertThat(versions.findById(plainId).orElseThrow().getSettings())
                .isEqualTo(new WorkflowSettings(
                        Duration.ofSeconds(30), Duration.ofMinutes(2), Duration.ofSeconds(30), 3, Duration.ofHours(1)));
    }
}
