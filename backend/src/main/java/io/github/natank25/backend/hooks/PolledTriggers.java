package io.github.natank25.backend.hooks;

import io.github.natank25.backend.connectors.PollRequest;
import io.github.natank25.backend.connectors.PollResult;
import io.github.natank25.backend.connectors.PolledEvent;
import io.github.natank25.backend.connectors.PolledTrigger;
import io.github.natank25.backend.connectors.StepException;
import io.github.natank25.backend.workflow.Node;
import io.github.natank25.backend.workflow.NodeKind;
import io.github.natank25.backend.workflow.NodeRepository;
import io.github.natank25.backend.workflow.Workflow;
import io.github.natank25.backend.workflow.WorkflowRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Polls the triggers of external services (subscriptions in {@code poll} mode) that are due, and starts one run per
 * new event. The event id given by the {@link PolledTrigger} is the occurrence's external id, so an event returned by
 * two polls starts one run (D9).
 *
 * <p>One poll takes three steps, so that no database transaction stays open during the call to the service:
 *
 * <ol>
 *   <li>Claim: lock the due subscription and move its {@code next_run_at} one interval ahead. No other worker polls it
 *       before then, and a poll that fails or a worker that stops is tried again at that time.
 *   <li>Poll the service, out of any transaction.
 *   <li>Record: store the new events and the new state in one transaction, unless the workflow was disabled or enabled
 *       again during the poll. The first poll after enabling only sets the state.
 * </ol>
 */
@Service
public class PolledTriggers {

    private static final Logger LOG = LoggerFactory.getLogger(PolledTriggers.class);

    private final SubscriptionRepository subscriptions;
    private final WorkflowRepository workflows;
    private final NodeRepository nodes;
    private final OccurrenceIntake intake;
    private final Map<String, PolledTrigger> triggers;
    private final TransactionTemplate transactions;

    public PolledTriggers(
            SubscriptionRepository subscriptions,
            WorkflowRepository workflows,
            NodeRepository nodes,
            OccurrenceIntake intake,
            ObjectProvider<PolledTrigger> triggers,
            TransactionTemplate transactions) {
        this.subscriptions = subscriptions;
        this.workflows = workflows;
        this.nodes = nodes;
        this.intake = intake;
        this.triggers = triggers.orderedStream()
                .collect(Collectors.toUnmodifiableMap(PolledTrigger::typeKey, Function.identity()));
        this.transactions = transactions;
    }

    /**
     * Polls the next due subscription.
     *
     * @return false when nothing was due
     */
    public boolean pollNextDue() {
        Instant now = Instant.now();
        Optional<Claim> claimed = transactions.execute(_ -> claim(now));
        if (claimed == null || claimed.isEmpty()) {
            return false;
        }
        Claim claim = claimed.get();
        if (claim.trigger() == null) {
            return true;
        }
        PollResult result;
        try {
            result = claim.trigger().poll(new PollRequest(claim.ownerId(), claim.config(), claim.state()));
        } catch (StepException | RuntimeException e) {
            LOG.warn(
                    "Could not poll subscription {} of workflow {}; next try at {}",
                    claim.id(),
                    claim.workflowId(),
                    claim.nextRunAt(),
                    e);
            return true;
        }
        try {
            transactions.executeWithoutResult(_ -> record(claim, result));
        } catch (RuntimeException e) {
            LOG.warn("Could not record the poll of subscription {}; next try at {}", claim.id(), claim.nextRunAt(), e);
        }
        return true;
    }

    /** Locks the next due subscription and moves its next poll one interval ahead. */
    private Optional<Claim> claim(Instant now) {
        return subscriptions
                .findByModeAndNextRunAtLessThanEqualOrderByNextRunAt(SubscriptionMode.POLL, now, Limit.of(1))
                .stream()
                .findFirst()
                .map(subscription -> {
                    Workflow workflow =
                            workflows.findById(subscription.getWorkflowId()).orElse(null);
                    Node node = workflow == null || workflow.getCurrentVersionId() == null
                            ? null
                            : nodes.findFirstByIdVersionIdAndKind(workflow.getCurrentVersionId(), NodeKind.TRIGGER)
                                    .orElse(null);
                    PolledTrigger trigger = node == null ? null : triggers.get(node.getTypeKey());
                    if (trigger == null) {
                        LOG.warn(
                                "Polling of workflow {} stopped: its trigger is not a polled trigger",
                                subscription.getWorkflowId());
                        subscription.setNextRunAt(null);
                        return new Claim(
                                subscription.getId(), subscription.getWorkflowId(), null, null, null, null, null);
                    }
                    // The database keeps microseconds: the time is compared with the stored one when the poll is
                    // recorded.
                    Instant nextRunAt =
                            now.plus(interval(trigger, node.getConfig())).truncatedTo(ChronoUnit.MICROS);
                    if (!intake.canStart(workflow)) {
                        // An owner or a service disabled by an administrator: the service is not called. The
                        // position is reset, so the events received meanwhile start nothing once it is enabled again.
                        subscription.setNextRunAt(nextRunAt);
                        subscription.setState(new HashMap<>());
                        return new Claim(
                                subscription.getId(), subscription.getWorkflowId(), null, null, null, null, null);
                    }
                    subscription.setNextRunAt(nextRunAt);
                    return new Claim(
                            subscription.getId(),
                            subscription.getWorkflowId(),
                            workflow.getOwnerId(),
                            trigger,
                            node.getConfig(),
                            Collections.unmodifiableMap(new HashMap<>(subscription.getState())),
                            nextRunAt);
                });
    }

    /** Stores the events and the state of a poll, unless the subscription changed since it was claimed. */
    private void record(Claim claim, PollResult result) {
        Subscription subscription = subscriptions.findLockedById(claim.id()).orElse(null);
        if (subscription == null
                || subscription.getMode() != SubscriptionMode.POLL
                || !claim.nextRunAt().equals(subscription.getNextRunAt())) {
            LOG.debug("Poll of subscription {} dropped: the workflow changed during the poll", claim.id());
            return;
        }
        if (!claim.state().isEmpty()) {
            for (PolledEvent event : result.events()) {
                intake.accept(claim.id(), event.id(), event.payload());
            }
        }
        if (result.state().isEmpty()) {
            LOG.warn("Trigger of workflow {} returned an empty state; the last one is kept", claim.workflowId());
        } else {
            subscription.setState(new HashMap<>(result.state()));
        }
    }

    /** The interval of the trigger, at least {@link PolledTrigger#MINIMUM_INTERVAL}. */
    static Duration interval(PolledTrigger trigger, Map<String, Object> config) {
        Duration interval;
        try {
            interval = trigger.interval(config);
        } catch (RuntimeException e) {
            interval = null;
        }
        return interval == null || interval.compareTo(PolledTrigger.MINIMUM_INTERVAL) < 0
                ? PolledTrigger.MINIMUM_INTERVAL
                : interval;
    }

    /** A claimed subscription. {@code trigger} is null when it is not polled this time. */
    private record Claim(
            UUID id,
            UUID workflowId,
            UUID ownerId,
            PolledTrigger trigger,
            Map<String, Object> config,
            Map<String, Object> state,
            Instant nextRunAt) {}
}
