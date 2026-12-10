package io.github.natank25.backend.connectors;

/** Evaluates the conditions of one {@code type_key}, such as {@code area.contains}. */
public interface ConditionRunner {

    /** The {@code type_key} of the condition nodes this runner handles. */
    String typeKey();

    /** Returns which branch to follow. */
    boolean evaluate(StepContext context) throws StepException;
}
