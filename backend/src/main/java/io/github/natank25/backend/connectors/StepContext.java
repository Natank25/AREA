package io.github.natank25.backend.connectors;

import java.util.Map;
import java.util.UUID;

/**
 * What a runner receives for one step.
 *
 * @param executionId the execution the step belongs to
 * @param ownerId the user who owns the workflow
 * @param nodeKey the key of the node being run
 * @param config the node configuration, with every {@code {{ ... }}} reference already replaced
 */
public record StepContext(UUID executionId, UUID ownerId, String nodeKey, Map<String, Object> config) {

    public StepContext {
        config = config == null ? Map.of() : config;
    }
}
