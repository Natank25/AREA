/**
 * Contracts between the engine, the catalog and the connectors: the runners ({@link
 * io.github.natank25.backend.connectors.ScheduledTrigger}, {@link
 * io.github.natank25.backend.connectors.PolledTrigger}, {@link
 * io.github.natank25.backend.connectors.ReactionRunner}, {@link
 * io.github.natank25.backend.connectors.ConditionRunner}), each of which describes itself with a {@link
 * io.github.natank25.backend.connectors.CapabilityDefinition}, and the {@link
 * io.github.natank25.backend.connectors.ConnectorService} each connector declares. Implementations live in
 * {@code connectors.<service>} subpackages and are found as Spring beans.
 */
package io.github.natank25.backend.connectors;
