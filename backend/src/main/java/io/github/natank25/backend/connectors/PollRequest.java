package io.github.natank25.backend.connectors;

import java.util.Map;
import java.util.UUID;

/**
 * What a {@link PolledTrigger} receives for one poll.
 *
 * @param ownerId the user who owns the workflow, whose connection the trigger uses
 * @param config the trigger node's config, as saved
 * @param state the state returned by the last poll; empty for the first poll
 */
public record PollRequest(UUID ownerId, Map<String, Object> config, Map<String, Object> state) {

    public PollRequest {
        config = config == null ? Map.of() : config;
        state = state == null ? Map.of() : state;
    }
}
