package io.github.natank25.backend.api.catalog;

import io.github.natank25.backend.api.config.ApiRoutes;
import io.github.natank25.backend.catalog.CatalogDefinitionRegistry;
import io.github.natank25.backend.catalog.CatalogResponse;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Current catalogue",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = CatalogResponse.class),
                                examples = @ExampleObject(name = "Available workflow capabilities", value = """
                                    {
                                      "services": [
                                        {
                                          "key": "area",
                                          "name": "AREA",
                                          "description": "Built-in AREA events and notifications.",
                                          "requiresOauth": false,
                                          "triggers": [
                                            {
                                              "key": "area.manual",
                                              "name": "Manual trigger",
                                              "description": "Starts the workflow when a user runs it from AREA.",
                                              "parameters": []
                                            }
                                          ],
                                          "reactions": [
                                            {
                                              "key": "area.notify",
                                              "name": "Send notification",
                                              "description": "Sends a notification through AREA.",
                                              "parameters": [
                                                {
                                                  "key": "message",
                                                  "name": "Message",
                                                  "type": "string",
                                                  "required": true,
                                                  "description": "Notification text."
                                                }
                                              ]
                                            }
                                          ]
                                        }
                                      ],
                                      "conditions": [
                                        {
                                          "key": "condition.compare",
                                          "name": "Compare values",
                                          "description": "Evaluates a comparison and selects the true or false workflow branch.",
                                          "parameters": [
                                            {"key": "left", "name": "Left value", "type": "any", "required": true, "description": "Value to compare."},
                                            {"key": "operator", "name": "Operator", "type": "string", "required": true, "description": "Comparison operator."},
                                            {"key": "right", "name": "Right value", "type": "any", "required": true, "description": "Value to compare against."}
                                          ]
                                        }
                                      ],
                                      "loops": []
                                    }
                                    """)))
    })
    public CatalogResponse catalog() {
        return catalogDefinitionRegistry.response(catalogServiceRepository.findAllByDisabledAtIsNullOrderByKeyAsc());
    }
}
