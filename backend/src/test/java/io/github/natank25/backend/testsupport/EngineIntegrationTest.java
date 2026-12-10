package io.github.natank25.backend.testsupport;

import io.github.natank25.backend.TestcontainersConfiguration;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.auth.UserRepository;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import io.github.natank25.backend.hooks.Subscription;
import io.github.natank25.backend.hooks.SubscriptionMode;
import io.github.natank25.backend.hooks.SubscriptionRepository;
import io.github.natank25.backend.workflow.Node;
import io.github.natank25.backend.workflow.NodeId;
import io.github.natank25.backend.workflow.NodeKind;
import io.github.natank25.backend.workflow.NodeRepository;
import io.github.natank25.backend.workflow.Workflow;
import io.github.natank25.backend.workflow.WorkflowRepository;
import io.github.natank25.backend.workflow.WorkflowSettings;
import io.github.natank25.backend.workflow.WorkflowVersion;
import io.github.natank25.backend.workflow.WorkflowVersionRepository;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Base class for tests of the execution engine against a real database. Tests are not wrapped in a
 * transaction, so commits, locks and concurrent workers behave as in production. Every user created
 * here is deleted after the test, which cascades to their workflows and executions.
 */
@SpringBootTest
@ActiveProfiles("api")
@Import(TestcontainersConfiguration.class)
public abstract class EngineIntegrationTest {

    @Autowired
    protected UserRepository users;

    @Autowired
    protected WorkflowRepository workflows;

    @Autowired
    protected WorkflowVersionRepository versions;

    @Autowired
    protected NodeRepository nodes;

    @Autowired
    protected SubscriptionRepository subscriptions;

    @Autowired
    protected CatalogServiceRepository services;

    @Autowired
    protected TransactionTemplate transactions;

    @AfterEach
    void deleteTestData() {
        users.deleteAll();
        services.findAll().forEach(service -> {
            service.setDisabledAt(null);
            services.save(service);
        });
    }

    protected UUID user() {
        return users.save(new User("user-" + UUID.randomUUID().toString().substring(0, 8)))
                .getId();
    }

    /** Saves an enabled workflow, its first version and its subscription. */
    protected TestWorkflow workflow(UUID ownerId, SubscriptionMode mode, WorkflowSettings settings, NodeSpec... specs) {
        return transactions.execute(status -> {
            Workflow workflow = workflows.save(new Workflow(ownerId, "test"));
            UUID versionId = saveVersion(workflow, 1, settings, specs);
            workflow.setEnabled(true);
            workflows.save(workflow);
            Subscription subscription =
                    subscriptions.save(new Subscription(workflow.getId(), specs[0].typeKey(), mode));
            return new TestWorkflow(workflow.getId(), versionId, subscription.getId());
        });
    }

    protected TestWorkflow workflow(UUID ownerId, NodeSpec... specs) {
        return workflow(ownerId, SubscriptionMode.MANUAL, WorkflowSettings.DEFAULTS, specs);
    }

    /** Saves a new version and makes it the current one. */
    protected UUID newVersion(UUID workflowId, WorkflowSettings settings, NodeSpec... specs) {
        return transactions.execute(status -> {
            Workflow workflow = workflows.findById(workflowId).orElseThrow();
            int next = versions.findAll().stream()
                            .filter(version -> version.getWorkflowId().equals(workflowId))
                            .mapToInt(WorkflowVersion::getVersion)
                            .max()
                            .orElse(0)
                    + 1;
            UUID versionId = saveVersion(workflow, next, settings, specs);
            workflows.save(workflow);
            return versionId;
        });
    }

    protected void setEnabled(UUID workflowId, boolean enabled) {
        Workflow workflow = workflows.findById(workflowId).orElseThrow();
        workflow.setEnabled(enabled);
        workflows.save(workflow);
    }

    protected void disableService(String key) {
        var service = services.findById(key).orElseThrow();
        service.setDisabledAt(java.time.Instant.now());
        services.save(service);
    }

    private UUID saveVersion(Workflow workflow, int number, WorkflowSettings settings, NodeSpec... specs) {
        UUID versionId = versions.save(new WorkflowVersion(workflow.getId(), number, settings))
                .getId();
        nodes.saveAll(Arrays.stream(specs).map(spec -> spec.toNode(versionId)).toList());
        workflow.setCurrentVersionId(versionId);
        return versionId;
    }

    public record TestWorkflow(UUID workflowId, UUID versionId, UUID subscriptionId) {}

    /** A node to save. The first node given to {@link #workflow} must be the trigger. */
    public record NodeSpec(
            String key,
            NodeKind kind,
            String typeKey,
            Map<String, Object> config,
            String next,
            String whenTrue,
            String whenFalse) {

        public static NodeSpec trigger(String typeKey, String next) {
            return trigger(typeKey, Map.of(), next);
        }

        public static NodeSpec trigger(String typeKey, Map<String, Object> config, String next) {
            return new NodeSpec("trigger", NodeKind.TRIGGER, typeKey, config, next, null, null);
        }

        public static NodeSpec reaction(String key, String typeKey, Map<String, Object> config, String next) {
            return new NodeSpec(key, NodeKind.REACTION, typeKey, config, next, null, null);
        }

        public static NodeSpec condition(
                String key, String typeKey, Map<String, Object> config, String whenTrue, String whenFalse) {
            return new NodeSpec(key, NodeKind.CONDITION, typeKey, config, null, whenTrue, whenFalse);
        }

        Node toNode(UUID versionId) {
            NodeId id = new NodeId(versionId, key);
            return kind == NodeKind.CONDITION
                    ? Node.condition(id, typeKey, config, whenTrue, whenFalse)
                    : Node.step(id, kind, typeKey, config, next);
        }
    }
}
