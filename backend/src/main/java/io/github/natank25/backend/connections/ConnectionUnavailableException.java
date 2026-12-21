package io.github.natank25.backend.connections;

import io.github.natank25.backend.connectors.StepException;

/**
 * No valid access token can be given for a user's connection. It is retryable only when the provider is temporarily
 * unavailable; otherwise the user, or an administrator, has to act first. A runner can let it through: the engine
 * handles it as any {@link StepException}.
 */
public class ConnectionUnavailableException extends StepException {

    public ConnectionUnavailableException(String message, boolean retryable) {
        super(message, retryable);
    }
}
