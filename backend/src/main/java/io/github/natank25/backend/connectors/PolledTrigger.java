package io.github.natank25.backend.connectors;

import io.github.natank25.backend.common.LocalizedMessage;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * A trigger that asks an external service for its new events, such as "a new mail arrived". The worker polls it
 * every {@link #interval} and starts one run per new event.
 *
 * <p>The trigger keeps its position in a state of its own, such as the time or the id of the last event seen. The
 * worker stores the state of the last poll and gives it to the next one. The first poll after the workflow is enabled
 * gets an empty state: its events are not fired, it only sets the position, so the events from before the workflow
 * was enabled start no run.
 */
public interface PolledTrigger extends TriggerCapability {

    /** The shortest time between two polls of a subscription. A shorter {@link #interval} is raised to it. */
    Duration MINIMUM_INTERVAL = Duration.ofMinutes(1);

    @Override
    List<LocalizedMessage> validate(Map<String, Object> config);

    /** The time between two polls of a node with this config. At least {@link #MINIMUM_INTERVAL}. */
    default Duration interval(Map<String, Object> config) {
        return Duration.ofMinutes(5);
    }

    /**
     * Reads the events that came after {@code request.state()}. It must not start anything itself, and it may return
     * events that an earlier poll already returned: the worker drops an event whose id it has already recorded.
     *
     * @return the new events, oldest first, and the new state, which must not be empty
     * @throws StepException when the service cannot be read. The state is kept and the next poll comes at the next
     *     interval, whether the failure is retryable or not.
     */
    PollResult poll(PollRequest request) throws StepException;
}
