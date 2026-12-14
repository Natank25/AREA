package io.github.natank25.backend.connectors;

/** Evaluates the conditions of one {@code type_key}, such as {@code area.contains}. */
public interface ConditionRunner extends Capability {

    /**
     * {@inheritDoc} Its outputs are left empty: the engine records the branch as {@code result}, and the
     * catalog adds that output to every condition.
     */
    @Override
    CapabilityDefinition definition();

    /**
     * Returns which branch to follow. A condition has no side effects, so a condition that times out
     * is retried.
     */
    boolean evaluate(StepContext context) throws StepException;
}
