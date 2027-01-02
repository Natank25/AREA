package io.github.natank25.backend.hooks;

import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.trigger;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.common.LocalizedMessage;
import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.ScheduledTrigger;
import io.github.natank25.backend.connectors.timer.EveryTrigger;
import io.github.natank25.backend.execution.ExecutionRepository;
import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import io.github.natank25.backend.testsupport.TestConnectorService;
import io.github.natank25.backend.workflow.WorkflowSettings;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@Import({TimerTriggersTests.BrokenTriggerConfiguration.class, TestConnectorService.class})
class TimerTriggersTests extends EngineIntegrationTest {

    private static final String BROKEN = "test.broken";

    @TestConfiguration(proxyBeanMethods = false)
    static class BrokenTriggerConfiguration {

        /** A scheduled trigger that throws while computing its next run. */
        @Bean
        ScheduledTrigger brokenTrigger() {
            return new ScheduledTrigger() {
                @Override
                public String typeKey() {
                    return BROKEN;
                }

                @Override
                public CapabilityDefinition definition() {
                    return new CapabilityDefinition(BROKEN, BROKEN, "Test trigger.", List.of(), List.of());
                }

                @Override
                public List<LocalizedMessage> validate(Map<String, Object> config) {
                    return List.of();
                }

                @Override
                public Optional<Instant> nextRun(Map<String, Object> config, Instant previous, Instant now) {
                    throw new IllegalStateException("broken trigger");
                }
            };
        }
    }

    @Autowired
    private TimerTriggers timerTriggers;

    @Autowired
    private ExecutionRepository executions;

    @Autowired
    private OccurrenceRepository occurrences;

    private TestWorkflow hourly(Instant nextRunAt) {
        TestWorkflow workflow = workflow(
                user(),
                SubscriptionMode.SCHEDULE,
                WorkflowSettings.DEFAULTS,
                trigger("timer.every", Map.of("every", "PT1H"), null));
        setNextRunAt(workflow, nextRunAt);
        return workflow;
    }

    @Test
    void dueScheduleQueuesOneExecutionAndMovesToTheNextSlot() {
        Instant due = Instant.now().minusSeconds(5).truncatedTo(ChronoUnit.MICROS);
        TestWorkflow workflow = hourly(due);

        assertThat(timerTriggers.fireNextDue()).isTrue();
        assertThat(timerTriggers.fireNextDue()).isFalse();

        assertThat(executionsOf(workflow)).isEqualTo(1);
        assertThat(nextRunAt(workflow)).isEqualTo(due.plus(Duration.ofHours(1)));
    }

    @Test
    void firedOccurrenceHasTheOutputsTheCatalogDeclares() {
        TestWorkflow workflow = hourly(Instant.now().minusSeconds(5).truncatedTo(ChronoUnit.MICROS));

        timerTriggers.fireNextDue();

        Map<String, Object> payload = occurrences.findAll().stream()
                .filter(occurrence -> occurrence.getSubscriptionId().equals(workflow.subscriptionId()))
                .findFirst()
                .orElseThrow()
                .getPayload();
        assertThat(payload.keySet())
                .containsExactlyInAnyOrderElementsOf(new EveryTrigger()
                        .definition().outputs().stream()
                                .map(OutputDefinition::key)
                                .toList());
    }

    @Test
    void sameScheduledTimeFiredTwiceCreatesOneExecution() {
        Instant due = Instant.now().minusSeconds(5).truncatedTo(ChronoUnit.MICROS);
        TestWorkflow workflow = hourly(due);
        timerTriggers.fireNextDue();
        setNextRunAt(workflow, due);

        assertThat(timerTriggers.fireNextDue()).isTrue();

        assertThat(executionsOf(workflow)).isEqualTo(1);
    }

    @Test
    void disabledWorkflowIsSkippedButItsScheduleAdvances() {
        Instant due = Instant.now().minusSeconds(5).truncatedTo(ChronoUnit.MICROS);
        TestWorkflow workflow = hourly(due);
        setEnabled(workflow.workflowId(), false);

        assertThat(timerTriggers.fireNextDue()).isTrue();

        assertThat(executionsOf(workflow)).isZero();
        assertThat(nextRunAt(workflow)).isAfter(Instant.now());
    }

    @Test
    void futureScheduleIsNotFired() {
        TestWorkflow workflow = hourly(Instant.now().plusSeconds(60));

        assertThat(timerTriggers.fireNextDue()).isFalse();
        assertThat(executionsOf(workflow)).isZero();
    }

    @Test
    void scheduleWithAnInvalidTriggerConfigStops() {
        Instant due = Instant.now().minusSeconds(5).truncatedTo(ChronoUnit.MICROS);
        TestWorkflow workflow = workflow(
                user(),
                SubscriptionMode.SCHEDULE,
                WorkflowSettings.DEFAULTS,
                trigger("timer.every", Map.of("every", "soon"), null));
        setNextRunAt(workflow, due);

        assertThat(timerTriggers.fireNextDue()).isTrue();

        assertThat(executionsOf(workflow)).isEqualTo(1);
        assertThat(nextRunAt(workflow)).isNull();
    }

    @Test
    void failingScheduleIsPostponedAndDoesNotBlockTheOthers() {
        Instant due = Instant.now().minusSeconds(10).truncatedTo(ChronoUnit.MICROS);
        TestWorkflow broken =
                workflow(user(), SubscriptionMode.SCHEDULE, WorkflowSettings.DEFAULTS, trigger(BROKEN, null));
        setNextRunAt(broken, due);
        TestWorkflow healthy = hourly(due.plusSeconds(5));

        Instant before = Instant.now();
        assertThat(timerTriggers.fireNextDue()).isTrue();
        assertThat(timerTriggers.fireNextDue()).isTrue();
        assertThat(timerTriggers.fireNextDue()).isFalse();

        assertThat(executionsOf(broken)).isZero();
        assertThat(nextRunAt(broken))
                .isAfterOrEqualTo(before.plus(TimerTriggers.RETRY_DELAY).truncatedTo(ChronoUnit.MICROS));
        assertThat(executionsOf(healthy)).isEqualTo(1);
        assertThat(nextRunAt(healthy)).isEqualTo(due.plusSeconds(5).plus(Duration.ofHours(1)));
    }

    private void setNextRunAt(TestWorkflow workflow, Instant nextRunAt) {
        Subscription subscription =
                subscriptions.findById(workflow.subscriptionId()).orElseThrow();
        subscription.setNextRunAt(nextRunAt);
        subscriptions.save(subscription);
    }

    private Instant nextRunAt(TestWorkflow workflow) {
        return subscriptions.findById(workflow.subscriptionId()).orElseThrow().getNextRunAt();
    }

    private long executionsOf(TestWorkflow workflow) {
        return executions.findAll().stream()
                .filter(execution -> execution.getWorkflowVersionId().equals(workflow.versionId()))
                .count();
    }
}
