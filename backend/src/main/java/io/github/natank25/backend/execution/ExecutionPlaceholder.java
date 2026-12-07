package io.github.natank25.backend.execution;

import io.github.natank25.backend.connectors.Connector;

/**
 * Temporary placeholder showing that execution depends on the {@link Connector} contract only.
 *
 * <p>Delete it once real execution types exist.
 */
public record ExecutionPlaceholder(Connector reaction) {}
