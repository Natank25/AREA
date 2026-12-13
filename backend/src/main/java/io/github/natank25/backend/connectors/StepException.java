package io.github.natank25.backend.connectors;

/**
 * A step failed. A retryable failure (a service that is unavailable, for example) lets the engine run
 * the job again later; any other failure ends the execution as failed. A step timeout is retryable
 * for conditions and for idempotent reactions only (see {@link ReactionRunner#idempotent()}), like a
 * step its worker left running.
 */
public class StepException extends Exception {

    private final boolean retryable;

    public StepException(String message, boolean retryable) {
        super(message);
        this.retryable = retryable;
    }

    public StepException(String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.retryable = retryable;
    }

    public static StepException permanent(String message) {
        return new StepException(message, false);
    }

    public static StepException retryable(String message, Throwable cause) {
        return new StepException(message, true, cause);
    }

    public boolean isRetryable() {
        return retryable;
    }
}
