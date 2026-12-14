package io.github.natank25.backend.connectors;

/**
 * A workflow capability provided by a connector bean. The catalog is built from these beans, so every
 * capability it lists has an implementation.
 */
public interface Capability {

    /**
     * The {@code type_key} of the nodes this bean handles, as {@code service.capability}, such as {@code
     * timer.every}. The service is the part before the first dot and must be a {@link ConnectorService}.
     */
    String typeKey();

    /** How the catalog describes this capability. Its key is {@link #typeKey()}. */
    CapabilityDefinition definition();
}
