package io.github.natank25.backend.workflow;

import io.github.natank25.backend.connectors.Connector;

/**
 * Temporary placeholder showing that workflows depend on the {@link Connector} contract only.
 *
 * <p>Delete it once real workflow types exist.
 */
public record WorkflowPlaceholder(Connector trigger) {}
