package io.github.natank25.backend.workflow;

/** The submitted nodes do not form a valid workflow definition. */
public class InvalidWorkflowDefinitionException extends RuntimeException {

    public InvalidWorkflowDefinitionException(String message) {
        super(message);
    }
}
