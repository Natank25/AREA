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
}
