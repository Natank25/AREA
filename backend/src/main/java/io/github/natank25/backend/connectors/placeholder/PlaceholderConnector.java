package io.github.natank25.backend.connectors.placeholder;

import io.github.natank25.backend.connectors.Connector;

/**
 * Temporary placeholder implementation living in a {@code connectors.<service>} subpackage.
 *
 * <p>Delete it once a real connector implementation exists.
 */
public final class PlaceholderConnector implements Connector {

    @Override
    public String serviceId() {
        return "placeholder";
    }
}
