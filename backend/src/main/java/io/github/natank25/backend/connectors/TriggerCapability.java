package io.github.natank25.backend.connectors;

import java.util.List;
import java.util.Map;

/**
 * A trigger: the action that starts a workflow. How it fires depends on its kind, such as {@link
 * ScheduledTrigger} or {@link PolledTrigger}; its output is the data of the event that started the run.
 */
public interface TriggerCapability extends Capability {

    /**
     * Lists the problems of a trigger node's config, one message per field, so a version with an
     * invalid config can be refused when it is saved. Empty when the config is valid.
     */
    default List<String> validate(Map<String, Object> config) {
        return List.of();
    }
}
