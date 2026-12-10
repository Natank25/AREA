package io.github.natank25.backend.hooks;

import java.util.UUID;

/** The workflow cannot be started by hand: it is disabled, has no manual trigger, or uses a disabled service. */
public class WorkflowNotTriggerableException extends RuntimeException {

    public WorkflowNotTriggerableException(UUID workflowId, String reason) {
        super("Workflow " + workflowId + " cannot be triggered: " + reason);
    }
}
