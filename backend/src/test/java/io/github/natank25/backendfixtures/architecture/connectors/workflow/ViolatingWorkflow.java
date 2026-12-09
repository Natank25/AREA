package io.github.natank25.backendfixtures.architecture.connectors.workflow;

import io.github.natank25.backendfixtures.architecture.connectors.connectors.acme.AcmeConnector;

/** Test-only violation: a workflow depending on a connector implementation. */
public record ViolatingWorkflow(AcmeConnector connector) {}
