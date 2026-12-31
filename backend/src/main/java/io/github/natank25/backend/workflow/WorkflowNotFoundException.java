package io.github.natank25.backend.workflow;

import io.github.natank25.backend.common.LocalizedException;
import io.github.natank25.backend.common.LocalizedMessage;
import java.util.UUID;

/** The workflow does not exist or belongs to another user. Both cases look the same to the caller. */
public class WorkflowNotFoundException extends LocalizedException {

    public WorkflowNotFoundException(UUID workflowId) {
        super(LocalizedMessage.of("error.workflow.notFound", "Workflow {0} not found", workflowId.toString()));
    }
}
