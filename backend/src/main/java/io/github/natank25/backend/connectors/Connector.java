package io.github.natank25.backend.connectors;

/**
 * Contract implemented by service connectors.
 *
 * <p>Temporary placeholder: it exists so that architecture rules have a concrete target. Replace it
 * with the real connector contract once the first connector is implemented.
 */
public interface Connector {

    /** Returns the identifier of the connected service. */
    String serviceId();
}
