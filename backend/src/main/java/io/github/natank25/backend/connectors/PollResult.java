package io.github.natank25.backend.connectors;

import java.util.List;
import java.util.Map;

/**
 * What a {@link PolledTrigger} returns for one poll.
 *
 * @param events the new events, oldest first
 * @param state the position to give to the next poll; it must not be empty
 */
public record PollResult(List<PolledEvent> events, Map<String, Object> state) {

    public PollResult {
        events = events == null ? List.of() : List.copyOf(events);
        state = state == null ? Map.of() : state;
    }
}
