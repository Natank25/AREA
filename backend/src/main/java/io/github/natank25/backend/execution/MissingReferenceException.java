package io.github.natank25.backend.execution;

import io.github.natank25.backend.connectors.StepException;

/** A {@code {{ ... }}} reference has no value. The step fails and is not retried. */
public class MissingReferenceException extends StepException {

    private final String reference;

    public MissingReferenceException(String reference) {
        super("No value for " + reference, false);
        this.reference = reference;
    }

    public String getReference() {
        return reference;
    }
}
