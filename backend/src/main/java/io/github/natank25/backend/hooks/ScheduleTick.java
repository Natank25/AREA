package io.github.natank25.backend.hooks;

import io.github.natank25.backend.common.AreaProperties;
import io.github.natank25.backend.workflow.Workflow;
import io.github.natank25.backend.workflow.WorkflowRepository;
import io.github.natank25.backend.workflow.WorkflowSettings;
import io.github.natank25.backend.workflow.WorkflowVersionRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fires scheduled triggers that are due. The scheduled time is the event id, so a tick repeated for
 * the same time creates no second execution. The next run is set from the {@code scheduleInterval}
 * of the workflow's current version. Cron expressions and the timer catalogue are left to #10.
 */
@Service
public class ScheduleTick {

    private final SubscriptionRepository subscriptions;
    private final WorkflowRepository workflows;
    private final WorkflowVersionRepository versions;
    private final OccurrenceIntake intake;
    private final AreaProperties properties;

    public ScheduleTick(
            SubscriptionRepository subscriptions,
            WorkflowRepository workflows,
            WorkflowVersionRepository versions,
            OccurrenceIntake intake,
            AreaProperties properties) {
        this.subscriptions = subscriptions;
        this.workflows = workflows;
        this.versions = versions;
        this.intake = intake;
        this.properties = properties;
    }

    /**
     * Fires the next due subscription, in one transaction.
     *
     * @return false when nothing was due
     */
    @Transactional
    public boolean fireNext() {
        Instant now = Instant.now();
        return subscriptions
                .findByModeAndNextRunAtLessThanEqualOrderByNextRunAt(SubscriptionMode.SCHEDULE, now, Limit.of(1))
                .stream()
                .findFirst()
                .map(subscription -> {
                    fire(subscription, now);
                    return true;
                })
                .orElse(false);
    }

    private void fire(Subscription subscription, Instant now) {
        Instant scheduledAt = subscription.getNextRunAt();
        intake.accept(
                subscription.getId(),
                scheduledAt.toString(),
                Map.of("scheduledAt", scheduledAt.toString(), "firedAt", now.toString()));
        subscription.setNextRunAt(nextRun(scheduledAt, intervalOf(subscription), now));
    }

    /** The first slot after {@code now}: runs missed while no worker was up are skipped. */
    static Instant nextRun(Instant scheduledAt, Duration interval, Instant now) {
        long missed = Duration.between(scheduledAt, now).toMillis() / interval.toMillis();
        return scheduledAt.plus(interval.multipliedBy(missed + 1));
    }

    private Duration intervalOf(Subscription subscription) {
        WorkflowSettings defaults = properties.getWorkflow().toSettings();
        return workflows
                .findById(subscription.getWorkflowId())
                .map(Workflow::getCurrentVersionId)
                .flatMap(versions::findById)
                .map(version -> version.getSettings().withDefaults(defaults))
                .orElse(defaults)
                .scheduleInterval();
    }
}
