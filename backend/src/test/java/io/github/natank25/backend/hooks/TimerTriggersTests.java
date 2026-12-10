package io.github.natank25.backend.hooks;

import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.trigger;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.execution.ExecutionRepository;
import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import io.github.natank25.backend.workflow.WorkflowSettings;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TimerTriggersTests extends EngineIntegrationTest {

    @Autowired
    private TimerTriggers timerTriggers;

    @Autowired
    private ExecutionRepository executions;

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
