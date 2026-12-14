package io.github.natank25.backend.connectors;

/**
 * A service of the catalog, such as {@code timer} or {@code google}, declared once per connector package.
 * Its capabilities are the beans whose {@code type_key} starts with {@code key.}. Whether it is enabled
 * and needs OAuth is stored in {@code catalog.services}.
 */
public interface ConnectorService {

    /** Stable service identifier, matching a {@code catalog.services} row. */
    String key();

    /** Display name. */
    String name();

    /** What the service provides. */
    String description();
}
