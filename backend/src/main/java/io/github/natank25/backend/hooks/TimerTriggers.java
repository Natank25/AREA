package io.github.natank25.backend.hooks;

import io.github.natank25.backend.connectors.ScheduledTrigger;
import io.github.natank25.backend.workflow.Node;
import io.github.natank25.backend.workflow.NodeKind;
import io.github.natank25.backend.workflow.NodeRepository;
import io.github.natank25.backend.workflow.Workflow;
import io.github.natank25.backend.workflow.WorkflowRepository;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fires timer triggers (subscriptions in {@code schedule} mode) that are due. The scheduled time is the event id, so a tick repeated for
 * the same time creates no second execution. The next run comes from the {@link ScheduledTrigger}
 * of the trigger node's {@code type_key}, read from the workflow's current version. A trigger that
 * cannot say when to fire next stops: its {@code next_run_at} is cleared.
 */
@Service
public class TimerTriggers {

    private static final Logger LOG = LoggerFactory.getLogger(TimerTriggers.class);

    private final SubscriptionRepository subscriptions;
    private final WorkflowRepository workflows;
    private final NodeRepository nodes;
    private final OccurrenceIntake intake;
    private final Map<String, ScheduledTrigger> triggers;

    public TimerTriggers(
            SubscriptionRepository subscriptions,
            WorkflowRepository workflows,
            NodeRepository nodes,
            OccurrenceIntake intake,
            ObjectProvider<ScheduledTrigger> triggers) {
        this.subscriptions = subscriptions;
        this.workflows = workflows;
        this.nodes = nodes;
        this.intake = intake;
        this.triggers = triggers.orderedStream()
                .collect(Collectors.toUnmodifiableMap(ScheduledTrigger::typeKey, Function.identity()));
    }

    /**
     * Fires the next due subscription, in one transaction.
     *
     * @return false when nothing was due
     */
    @Transactional
    public boolean fireNextDue() {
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
        Optional<Instant> next = triggerNode(subscription)
                .flatMap(node -> Optional.ofNullable(triggers.get(node.getTypeKey()))
                        .flatMap(trigger -> trigger.nextRun(node.getConfig(), scheduledAt, now)));
        if (next.isEmpty()) {
            LOG.warn("Schedule of workflow {} stopped: no next run", subscription.getWorkflowId());
        }
        subscription.setNextRunAt(next.orElse(null));
    }

    private Optional<Node> triggerNode(Subscription subscription) {
        return workflows
                .findById(subscription.getWorkflowId())
                .map(Workflow::getCurrentVersionId)
                .flatMap(versionId -> nodes.findByIdVersionId(versionId).stream()
                        .filter(node -> node.getKind() == NodeKind.TRIGGER)
                        .findFirst());
    }
}
