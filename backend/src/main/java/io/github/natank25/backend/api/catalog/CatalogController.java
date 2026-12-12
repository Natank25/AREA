package io.github.natank25.backend.api.catalog;

import io.github.natank25.backend.api.config.ApiRoutes;
import io.github.natank25.backend.catalog.CatalogDefinitionRegistry;
import io.github.natank25.backend.catalog.CatalogResponse;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
    @Operation(summary = "List available workflow capabilities", description = """
        Returns enabled services and their configured triggers and reactions, plus the
        built-in condition and loop definitions. Services disabled by an administrator
        are omitted. An empty `loops` array means that no loop node types are currently
        available. Capability keys are stable identifiers for workflow definitions.
        """, tags = "Catalog")
    @ApiResponse(responseCode = "200", description = "Current catalogue")
    public CatalogResponse catalog() {
        return catalogDefinitionRegistry.response(catalogServiceRepository.findAllByDisabledAtIsNullOrderByKeyAsc());
    }
}
