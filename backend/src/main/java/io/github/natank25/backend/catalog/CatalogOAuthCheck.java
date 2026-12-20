package io.github.natank25.backend.catalog;

import io.github.natank25.backend.connectors.ConnectorService;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Stops the startup when {@code catalog.services.requires_oauth} contradicts the connector, which declares an {@link
 * io.github.natank25.backend.connectors.OAuthDefinition} exactly when its service uses OAuth.
 */
@Component
@Profile("api")
class CatalogOAuthCheck implements ApplicationRunner {

    private final List<ConnectorService> connectors;
    private final CatalogServiceRepository services;

    CatalogOAuthCheck(List<ConnectorService> connectors, CatalogServiceRepository services) {
        this.connectors = connectors;
        this.services = services;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        for (ConnectorService connector : connectors) {
            boolean declared = connector.oauth().isPresent();
            services.findById(connector.key())
                    .filter(service -> service.isRequiresOauth() != declared)
                    .ifPresent(service -> {
                        throw new IllegalStateException("catalog.services.requires_oauth is "
                                + service.isRequiresOauth() + " for " + connector.key() + ", but its connector "
                                + (declared ? "declares" : "does not declare") + " an OAuth definition");
                    });
        }
    }
}
