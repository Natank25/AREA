package io.github.natank25.backend.catalog;

import io.github.natank25.backend.connectors.ConnectorService;
import java.util.List;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Adds a {@code catalog.services} row for each {@link ConnectorService} that has none, so a new connector needs no
 * migration. An existing row is left as it is: whether an administrator disabled the service is kept. A row whose
 * connector was removed is kept too, as connections still reference it; the catalog ignores it.
 *
 * <p>It runs once every singleton is created, after the Flyway migration and before the web server takes requests.
 */
@Component
@Profile("api")
class CatalogServiceSync implements SmartInitializingSingleton {

    private final List<ConnectorService> connectors;
    private final JdbcTemplate jdbc;

    CatalogServiceSync(List<ConnectorService> connectors, JdbcTemplate jdbc) {
        this.connectors = connectors;
        this.jdbc = jdbc;
    }

    @Override
    public void afterSingletonsInstantiated() {
        for (ConnectorService connector : connectors) {
            jdbc.update("INSERT INTO catalog.services (key) VALUES (?) ON CONFLICT (key) DO NOTHING", connector.key());
        }
    }
}
