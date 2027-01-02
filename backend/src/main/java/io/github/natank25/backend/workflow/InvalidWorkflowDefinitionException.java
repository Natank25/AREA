package io.github.natank25.backend.workflow;

import io.github.natank25.backend.common.LocalizedMessage;
import java.util.List;
import java.util.stream.Collectors;

/** The submitted nodes do not form a valid workflow definition. */
public class InvalidWorkflowDefinitionException extends RuntimeException {

    private final transient List<LocalizedMessage> errors;

    public InvalidWorkflowDefinitionException(LocalizedMessage error) {
        this(List.of(error));
    }

    /** @param errors the problems of the definition, at least one */
    public InvalidWorkflowDefinitionException(List<LocalizedMessage> errors) {
        super(errors.stream().map(LocalizedMessage::english).collect(Collectors.joining("; ")));
        this.errors = List.copyOf(errors);
    }

    public List<LocalizedMessage> errors() {
        return errors;
    }
}
