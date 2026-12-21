package io.github.natank25.backend.connectors;

import java.util.Optional;

/**
 * A service of the catalog, such as {@code timer} or {@code google}, declared once per connector package.
 * Its capabilities are the beans whose {@code type_key} starts with {@code key.}. Whether it is enabled
 * is stored in {@code catalog.services}.
 */
public interface ConnectorService {

    /** Stable service identifier, matching a {@code catalog.services} row. */
    String key();

    /** Display name. */
    String name();

    /** What the service provides. */
    String description();

    /**
     * How users connect their account, or empty when the service needs no OAuth connection. It must agree with
     * {@code catalog.services.requires_oauth}.
     */
    default Optional<OAuthDefinition> oauth() {
        return Optional.empty();
    }
}
