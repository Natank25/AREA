package io.github.natank25.backend.execution;

import io.github.natank25.backend.common.LocalizedException;
import io.github.natank25.backend.common.LocalizedMessage;
import java.util.UUID;

/** The execution does not exist or belongs to another user. Both cases look the same to the caller. */
public class ExecutionNotFoundException extends LocalizedException {

    public ExecutionNotFoundException(UUID executionId) {
        super(LocalizedMessage.of("error.execution.notFound", "Execution {0} not found", executionId.toString()));
    }
}
