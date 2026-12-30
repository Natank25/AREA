package io.github.natank25.backend.connectors;

import java.util.Map;
import java.util.Objects;

/**
 * An event found by a {@link PolledTrigger}.
 *
 * @param id the event's id at the service, such as a mail id. A second event with the same id for the same workflow
 *     starts no run (D9).
 * @param payload the output of the trigger for the run it starts
 */
public record PolledEvent(String id, Map<String, Object> payload) {

    public PolledEvent {
        Objects.requireNonNull(id, "id");
        payload = payload == null ? Map.of() : payload;
    }
}
