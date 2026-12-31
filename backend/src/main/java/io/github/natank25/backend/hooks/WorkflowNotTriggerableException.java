package io.github.natank25.backend.hooks;

import io.github.natank25.backend.common.LocalizedException;
import io.github.natank25.backend.common.LocalizedMessage;
import java.util.UUID;

/** The workflow cannot be started by hand: it is disabled, has no manual trigger, or uses a disabled service. */
public class WorkflowNotTriggerableException extends LocalizedException {

    public WorkflowNotTriggerableException(UUID workflowId, LocalizedMessage reason) {
        super(LocalizedMessage.of(
                "error.workflow.notTriggerable", "Workflow {0} cannot be started: {1}", workflowId.toString(), reason));
    }
}
