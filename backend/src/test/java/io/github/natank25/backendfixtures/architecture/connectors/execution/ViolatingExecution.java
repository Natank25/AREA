package io.github.natank25.backendfixtures.architecture.connectors.execution;

import io.github.natank25.backendfixtures.architecture.connectors.connectors.acme.AcmeConnector;

/** Test-only violation: execution depending on a connector implementation. */
public record ViolatingExecution(AcmeConnector connector) {}
