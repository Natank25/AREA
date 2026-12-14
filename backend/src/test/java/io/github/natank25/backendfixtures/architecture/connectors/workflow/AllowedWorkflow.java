package io.github.natank25.backendfixtures.architecture.connectors.workflow;

import io.github.natank25.backendfixtures.architecture.connectors.connectors.FixtureConnector;

/** Test-only allowed dependency: a workflow depending on the connector contract. */
public record AllowedWorkflow(FixtureConnector connector) {}
