package io.github.natank25.backend.hooks;

import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.trigger;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.execution.ExecutionRepository;
import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import io.github.natank25.backend.workflow.WorkflowSettings;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ScheduleTickTests extends EngineIntegrationTest {

    @Autowired
    private ScheduleTick tick;

    @Autowired
    private ExecutionRepository executions;

    private TestWorkflow hourly(Instant nextRunAt) {
        TestWorkflow workflow = workflow(
                user(),
                SubscriptionMode.SCHEDULE,
                new WorkflowSettings(null, null, null, null, Duration.ofHours(1)),
                trigger("timer.every", null));
        setNextRunAt(workflow, nextRunAt);
        return workflow;
    }

    @Test
    void dueScheduleQueuesOneExecutionAndMovesToTheNextSlot() {
        Instant due = Instant.now().minusSeconds(5).truncatedTo(ChronoUnit.MICROS);
        TestWorkflow workflow = hourly(due);

        assertThat(tick.fireNext()).isTrue();
        assertThat(tick.fireNext()).isFalse();

        assertThat(executionsOf(workflow)).isEqualTo(1);
        assertThat(nextRunAt(workflow)).isEqualTo(due.plus(Duration.ofHours(1)));
    }

    @Test
    void sameScheduledTimeFiredTwiceCreatesOneExecution() {
        Instant due = Instant.now().minusSeconds(5).truncatedTo(ChronoUnit.MICROS);
        TestWorkflow workflow = hourly(due);
        tick.fireNext();
        setNextRunAt(workflow, due);

        assertThat(tick.fireNext()).isTrue();

        assertThat(executionsOf(workflow)).isEqualTo(1);
    }

    @Test
    void disabledWorkflowIsSkippedButItsScheduleAdvances() {
        Instant due = Instant.now().minusSeconds(5).truncatedTo(ChronoUnit.MICROS);
        TestWorkflow workflow = hourly(due);
        setEnabled(workflow.workflowId(), false);

        assertThat(tick.fireNext()).isTrue();

        assertThat(executionsOf(workflow)).isZero();
        assertThat(nextRunAt(workflow)).isAfter(Instant.now());
    }

    @Test
    void futureScheduleIsNotFired() {
        TestWorkflow workflow = hourly(Instant.now().plusSeconds(60));

        assertThat(tick.fireNext()).isFalse();
        assertThat(executionsOf(workflow)).isZero();
    }

    @Test
    void missedRunsAreSkipped() {
        Instant scheduled = Instant.parse("2026-01-01T00:00:00Z");
        Instant now = Instant.parse("2026-01-01T05:30:00Z");

        assertThat(ScheduleTick.nextRun(scheduled, Duration.ofHours(1), now))
                .isEqualTo(Instant.parse("2026-01-01T06:00:00Z"));
        assertThat(ScheduleTick.nextRun(scheduled, Duration.ofHours(1), scheduled))
                .isEqualTo(Instant.parse("2026-01-01T01:00:00Z"));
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
