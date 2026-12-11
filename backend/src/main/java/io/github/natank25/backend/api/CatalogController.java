package io.github.natank25.backend.api;

import io.github.natank25.backend.catalog.CatalogDefinitionRegistry;
import io.github.natank25.backend.catalog.CatalogResponse;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("api")
public class CatalogController {

    private final CatalogServiceRepository catalogServiceRepository;
    private final CatalogDefinitionRegistry catalogDefinitionRegistry;

    public CatalogController(
            CatalogServiceRepository catalogServiceRepository, CatalogDefinitionRegistry catalogDefinitionRegistry) {
        this.catalogServiceRepository = catalogServiceRepository;
        this.catalogDefinitionRegistry = catalogDefinitionRegistry;
    }

    @GetMapping(value = ApiRoutes.CATALOG, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "List available services, triggers, reactions and their parameters")
    public CatalogResponse catalog() {
        return catalogDefinitionRegistry.response(catalogServiceRepository.findAllByDisabledAtIsNullOrderByKeyAsc());
    }
}
