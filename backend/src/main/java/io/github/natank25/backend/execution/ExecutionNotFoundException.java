package io.github.natank25.backend.execution;

import java.util.UUID;

/** The execution does not exist or belongs to another user. Both cases look the same to the caller. */
public class ExecutionNotFoundException extends RuntimeException {

    public ExecutionNotFoundException(UUID executionId) {
        super("Execution " + executionId + " not found");
    }
}
