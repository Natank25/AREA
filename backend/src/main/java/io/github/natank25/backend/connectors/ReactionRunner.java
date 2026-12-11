package io.github.natank25.backend.connectors;

import java.util.Map;

/** Runs the reactions of one {@code type_key}, such as {@code google.send_mail}. */
public interface ReactionRunner {

    /** The {@code type_key} of the reaction nodes this runner handles. */
    String typeKey();

    /**
     * Runs the reaction and returns its output, which later steps can reference. The call may be
     * interrupted when the step timeout of the workflow is reached.
     */
    Map<String, Object> run(StepContext context) throws StepException;

    /**
     * Whether running the reaction twice with the same input has the same effect as running it once.
     * A call that reaches the step timeout may still complete after it is cancelled (a connector
     * that ignores the interrupt, a request the service already received), so a timed-out reaction
     * is retried only when it is idempotent; otherwise the execution fails. Other retryable failures
     * are retried either way: the runner decides when it throws them.
     */
    default boolean idempotent() {
        return false;
    }
}
