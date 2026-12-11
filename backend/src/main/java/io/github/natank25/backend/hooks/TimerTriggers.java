package io.github.natank25.backend.hooks;

import io.github.natank25.backend.connectors.ScheduledTrigger;
import io.github.natank25.backend.workflow.Node;
import io.github.natank25.backend.workflow.NodeKind;
import io.github.natank25.backend.workflow.NodeRepository;
import io.github.natank25.backend.workflow.Workflow;
import io.github.natank25.backend.workflow.WorkflowRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Fires timer triggers (subscriptions in {@code schedule} mode) that are due. The scheduled time is the event id, so a tick repeated for
 * the same time creates no second execution. The next run comes from the {@link ScheduledTrigger}
 * of the trigger node's {@code type_key}, read from the workflow's current version. A trigger that
 * cannot say when to fire next stops: its {@code next_run_at} is cleared.
 *
 * <p>When firing a subscription fails, its transaction is rolled back and its {@code next_run_at} is
 * moved {@link #RETRY_DELAY} ahead, so it no longer comes first and the other due subscriptions still
 * fire.
 */
@Service
public class TimerTriggers {

    private static final Logger LOG = LoggerFactory.getLogger(TimerTriggers.class);

    /** How long a subscription that failed to fire waits before it is tried again. */
    static final Duration RETRY_DELAY = Duration.ofMinutes(1);

    private final SubscriptionRepository subscriptions;
    private final WorkflowRepository workflows;
    private final NodeRepository nodes;
    private final OccurrenceIntake intake;
    private final Map<String, ScheduledTrigger> triggers;
    private final TransactionTemplate transactions;

    public TimerTriggers(
            SubscriptionRepository subscriptions,
            WorkflowRepository workflows,
            NodeRepository nodes,
            OccurrenceIntake intake,
            ObjectProvider<ScheduledTrigger> triggers,
            TransactionTemplate transactions) {
        this.subscriptions = subscriptions;
        this.workflows = workflows;
        this.nodes = nodes;
        this.intake = intake;
        this.triggers = triggers.orderedStream()
                .collect(Collectors.toUnmodifiableMap(ScheduledTrigger::typeKey, Function.identity()));
        this.transactions = transactions;
    }

    /**
     * Fires the next due subscription, in one transaction. If firing it fails, it is postponed by
     * {@link #RETRY_DELAY} in a second transaction.
     *
     * @return false when nothing was due
     */
    public boolean fireNextDue() {
        Instant now = Instant.now();
        AtomicReference<Due> picked = new AtomicReference<>();
        try {
            return Boolean.TRUE.equals(transactions.execute(status ->
                    subscriptions
                            .findByModeAndNextRunAtLessThanEqualOrderByNextRunAt(
                                    SubscriptionMode.SCHEDULE, now, Limit.of(1))
                            .stream()
                            .findFirst()
                            .map(subscription -> {
                                picked.set(new Due(subscription.getId(), subscription.getNextRunAt()));
                                fire(subscription, now);
                                return true;
                            })
                            .orElse(false)));
        } catch (RuntimeException e) {
            Due due = picked.get();
            if (due == null) {
                throw e;
            }
            LOG.warn(
                    "Could not fire subscription {} planned at {}; retrying in {}",
                    due.id(),
                    due.scheduledAt(),
                    RETRY_DELAY,
                    e);
            postpone(due, now.plus(RETRY_DELAY));
            return true;
        }
    }

    /** Moves a subscription's run, unless another worker has fired it since. */
    private void postpone(Due due, Instant retryAt) {
        transactions.executeWithoutResult(status -> subscriptions
                .findLockedById(due.id())
                .filter(subscription -> due.scheduledAt().equals(subscription.getNextRunAt()))
                .ifPresent(subscription -> subscription.setNextRunAt(retryAt)));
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
                .flatMap(versionId -> nodes.findFirstByIdVersionIdAndKind(versionId, NodeKind.TRIGGER));
    }

    private record Due(UUID id, Instant scheduledAt) {}
}
