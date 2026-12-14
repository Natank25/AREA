package io.github.natank25.backend.connectors;

/**
 * A trigger: the action that starts a workflow. How it fires depends on its kind, such as {@link
 * ScheduledTrigger}; its output is the data of the event that started the run.
 */
public interface TriggerCapability extends Capability {}
