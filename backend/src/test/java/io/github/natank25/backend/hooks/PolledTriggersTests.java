package io.github.natank25.backend.hooks;

import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.trigger;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.natank25.backend.api.workflow.WorkflowActivationService;
import io.github.natank25.backend.connectors.PollResult;
import io.github.natank25.backend.connectors.PolledEvent;
import io.github.natank25.backend.connectors.PolledTrigger;
import io.github.natank25.backend.connectors.StepException;
import io.github.natank25.backend.execution.ExecutionRepository;
import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import io.github.natank25.backend.testsupport.ScriptedPolledTrigger;
import io.github.natank25.backend.testsupport.TestConnectorService;
import io.github.natank25.backend.workflow.InvalidWorkflowDefinitionException;
import io.github.natank25.backend.workflow.WorkflowSettings;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import({ScriptedPolledTrigger.class, TestConnectorService.class})
class PolledTriggersTests extends EngineIntegrationTest {

    private static final Map<String, Object> SEEN_ONE = Map.of("last", "1");

    @Autowired
    private PolledTriggers polledTriggers;

    @Autowired
    private ScriptedPolledTrigger trigger;

    @Autowired
    private WorkflowActivationService activation;

    @Autowired
    private ExecutionRepository executions;

    @Autowired
    private OccurrenceRepository occurrences;

    @BeforeEach
    void resetScript() {
        trigger.reset();
    }

    /** A workflow whose subscription is due now, with {@code state} as the state of the last poll. */
    private TestWorkflow due(Map<String, Object> state) {
        return due(state, Map.of(), Instant.now().minusSeconds(5));
    }

    private TestWorkflow due(Map<String, Object> state, Map<String, Object> config, Instant nextRunAt) {
        TestWorkflow workflow = workflow(
                user(),
                SubscriptionMode.POLL,
                WorkflowSettings.DEFAULTS,
                trigger(ScriptedPolledTrigger.TYPE_KEY, config, null));
        Subscription subscription =
                subscriptions.findById(workflow.subscriptionId()).orElseThrow();
        subscription.setState(state);
        subscription.setNextRunAt(nextRunAt.truncatedTo(ChronoUnit.MICROS));
        subscriptions.save(subscription);
        return workflow;
    }

    private static PolledEvent event(String id) {
        return new PolledEvent(id, Map.of("id", id));
    }

    @Test
    void firstPollOnlySetsTheState() {
        TestWorkflow workflow = due(Map.of());
        trigger.then(_ -> new PollResult(List.of(event("1")), SEEN_ONE));

        Instant before = Instant.now();
        assertThat(polledTriggers.pollNextDue()).isTrue();

        assertThat(executionsOf(workflow)).isZero();
        assertThat(subscription(workflow).getState()).isEqualTo(SEEN_ONE);
        assertThat(subscription(workflow).getNextRunAt())
                .isAfterOrEqualTo(before.plus(Duration.ofMinutes(5)).truncatedTo(ChronoUnit.MICROS));
    }

    @Test
    void nextPollStartsOneRunPerNewEvent() {
        TestWorkflow workflow = due(SEEN_ONE);
        trigger.then(_ -> new PollResult(List.of(event("2"), event("3")), Map.of("last", "3")));

        polledTriggers.pollNextDue();

        assertThat(trigger.requests()).singleElement().satisfies(request -> {
            assertThat(request.state()).isEqualTo(SEEN_ONE);
            assertThat(request.ownerId())
                    .isEqualTo(workflows
                            .findById(workflow.workflowId())
                            .orElseThrow()
                            .getOwnerId());
        });
        assertThat(executionsOf(workflow)).isEqualTo(2);
        assertThat(occurrencesOf(workflow))
                .extracting(Occurrence::getPayload)
                .containsExactlyInAnyOrder(Map.of("id", "2"), Map.of("id", "3"));
        assertThat(subscription(workflow).getState()).isEqualTo(Map.of("last", "3"));
    }

    @Test
    void anEventReturnedTwiceStartsOneRun() {
        TestWorkflow workflow = due(SEEN_ONE);
        trigger.then(_ -> new PollResult(List.of(event("2")), Map.of("last", "2")))
                .then(_ -> new PollResult(List.of(event("2"), event("3")), Map.of("last", "3")));

        polledTriggers.pollNextDue();
        makeDue(workflow);
        polledTriggers.pollNextDue();

        assertThat(executionsOf(workflow)).isEqualTo(2);
    }

    @Test
    void aFailedPollKeepsItsStateAndDoesNotBlockTheOthers() {
        TestWorkflow failing = due(SEEN_ONE, Map.of(), Instant.now().minusSeconds(10));
        TestWorkflow healthy = due(SEEN_ONE, Map.of(), Instant.now().minusSeconds(5));
        trigger.then(_ -> {
                    throw StepException.retryable("service unavailable", null);
                })
                .then(_ -> new PollResult(List.of(event("2")), Map.of("last", "2")));

        Instant before = Instant.now();
        assertThat(polledTriggers.pollNextDue()).isTrue();
        assertThat(polledTriggers.pollNextDue()).isTrue();
        assertThat(polledTriggers.pollNextDue()).isFalse();

        assertThat(executionsOf(failing)).isZero();
        assertThat(subscription(failing).getState()).isEqualTo(SEEN_ONE);
        assertThat(subscription(failing).getNextRunAt())
                .isAfterOrEqualTo(before.plus(Duration.ofMinutes(5)).truncatedTo(ChronoUnit.MICROS));
        assertThat(executionsOf(healthy)).isEqualTo(1);
    }

    @Test
    void aTriggerThatThrowsKeepsItsState() {
        TestWorkflow workflow = due(SEEN_ONE);
        trigger.then(_ -> {
            throw new IllegalStateException("bug");
        });

        assertThat(polledTriggers.pollNextDue()).isTrue();

        assertThat(subscription(workflow).getState()).isEqualTo(SEEN_ONE);
        assertThat(subscription(workflow).getNextRunAt()).isAfter(Instant.now());
    }

    @Test
    void aWorkflowDisabledDuringThePollKeepsItsState() {
        TestWorkflow workflow = due(SEEN_ONE);
        trigger.then(_ -> {
            activation.disable(ownerOf(workflow), workflow.workflowId());
            return new PollResult(List.of(event("2")), Map.of("last", "2"));
        });

        polledTriggers.pollNextDue();

        assertThat(executionsOf(workflow)).isZero();
        assertThat(subscription(workflow).getState()).isEqualTo(SEEN_ONE);
        assertThat(subscription(workflow).getNextRunAt()).isNull();
    }

    @Test
    void aDisabledServiceIsNotCalledAndStartsAgainFromANewPosition() {
        TestWorkflow workflow = due(SEEN_ONE);
        disableService(TestConnectorService.KEY);

        assertThat(polledTriggers.pollNextDue()).isTrue();

        assertThat(trigger.requests()).isEmpty();
        assertThat(subscription(workflow).getState()).isEmpty();
        assertThat(subscription(workflow).getNextRunAt()).isAfter(Instant.now());
    }

    @Test
    void aDisabledOwnerIsNotPolled() {
        TestWorkflow workflow = due(SEEN_ONE);
        var owner = users.findById(ownerOf(workflow)).orElseThrow();
        owner.setDisabledAt(Instant.now());
        users.save(owner);

        assertThat(polledTriggers.pollNextDue()).isTrue();

        assertThat(trigger.requests()).isEmpty();
    }

    @Test
    void anEmptyStateIsNotStored() {
        TestWorkflow workflow = due(SEEN_ONE);
        trigger.then(_ -> new PollResult(List.of(event("2")), Map.of()));

        polledTriggers.pollNextDue();

        assertThat(executionsOf(workflow)).isEqualTo(1);
        assertThat(subscription(workflow).getState()).isEqualTo(SEEN_ONE);
    }

    @Test
    void anIntervalShorterThanTheMinimumIsRaised() {
        TestWorkflow workflow =
                due(SEEN_ONE, Map.of("interval", "PT1S"), Instant.now().minusSeconds(5));
        trigger.then(_ -> new PollResult(List.of(), SEEN_ONE));

        Instant before = Instant.now();
        polledTriggers.pollNextDue();

        assertThat(subscription(workflow).getNextRunAt())
                .isAfterOrEqualTo(before.plus(PolledTrigger.MINIMUM_INTERVAL).truncatedTo(ChronoUnit.MICROS));
    }

    @Test
    void nothingIsPolledBeforeItsTime() {
        due(SEEN_ONE, Map.of(), Instant.now().plusSeconds(60));

        assertThat(polledTriggers.pollNextDue()).isFalse();
        assertThat(trigger.requests()).isEmpty();
    }

    @Test
    void enablingAPolledWorkflowPollsItSoonFromAnEmptyState() {
        TestWorkflow workflow = due(SEEN_ONE, Map.of(), Instant.now().plusSeconds(3600));
        setEnabled(workflow.workflowId(), false);

        Instant before = Instant.now().truncatedTo(ChronoUnit.MICROS);
        activation.enable(ownerOf(workflow), workflow.workflowId());

        Subscription subscription = subscription(workflow);
        assertThat(subscription.getMode()).isEqualTo(SubscriptionMode.POLL);
        assertThat(subscription.getState()).isEmpty();
        assertThat(subscription.getNextRunAt()).isBetween(before, Instant.now());
    }

    @Test
    void enablingAPolledWorkflowWithAnInvalidConfigIsRefused() {
        TestWorkflow workflow =
                due(SEEN_ONE, Map.of("interval", "often"), Instant.now().plusSeconds(3600));
        setEnabled(workflow.workflowId(), false);

        assertThatThrownBy(() -> activation.enable(ownerOf(workflow), workflow.workflowId()))
                .isInstanceOf(InvalidWorkflowDefinitionException.class)
                .hasMessageContaining("interval must be an ISO-8601 duration");
    }

    private void makeDue(TestWorkflow workflow) {
        Subscription subscription = subscription(workflow);
        subscription.setNextRunAt(Instant.now().minusSeconds(1).truncatedTo(ChronoUnit.MICROS));
        subscriptions.save(subscription);
    }

    private Subscription subscription(TestWorkflow workflow) {
        return subscriptions.findById(workflow.subscriptionId()).orElseThrow();
    }

    private java.util.UUID ownerOf(TestWorkflow workflow) {
        return workflows.findById(workflow.workflowId()).orElseThrow().getOwnerId();
    }

    private List<Occurrence> occurrencesOf(TestWorkflow workflow) {
        return occurrences.findAll().stream()
                .filter(occurrence -> occurrence.getSubscriptionId().equals(workflow.subscriptionId()))
                .toList();
    }

    private long executionsOf(TestWorkflow workflow) {
        return executions.findAll().stream()
                .filter(execution -> execution.getWorkflowVersionId().equals(workflow.versionId()))
                .count();
    }
}
