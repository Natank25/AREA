package io.github.natank25.backend.workflow;

import java.util.UUID;

/** The workflow does not exist or belongs to another user. Both cases look the same to the caller. */
public class WorkflowNotFoundException extends RuntimeException {

    public WorkflowNotFoundException(UUID workflowId) {
        super("Workflow " + workflowId + " not found");
    }
}
