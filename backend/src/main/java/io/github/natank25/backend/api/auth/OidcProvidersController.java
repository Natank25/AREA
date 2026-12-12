package io.github.natank25.backend.api.auth;

import io.github.natank25.backend.api.auth.OidcProvidersResponse.Provider;
import io.github.natank25.backend.api.config.ApiRoutes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.Comparator;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("api")
public class OidcProvidersController {

    private final OidcProvidersProperties properties;

    public OidcProvidersController(OidcProvidersProperties properties) {
        this.properties = properties;
    }

    @GetMapping(value = ApiRoutes.OIDC_PROVIDERS, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "List configured OIDC providers", description = """
        Returns public identifiers and display names for identity providers configured
        by the server. Returns an empty array when no providers are configured.
        Client secrets, issuer credentials and other private configuration are never returned.
        """, tags = "Authentication")
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Configured providers, possibly an empty list",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = OidcProvidersResponse.class),
                                examples = {
                                    @ExampleObject(name = "Providers configured", value = """
                                        {
                                          "providers": [
                                            {"key": "google", "name": "Google"},
                                            {"key": "microsoft", "name": "Microsoft"}
                                          ]
                                        }
                                        """),
                                    @ExampleObject(name = "No providers configured", value = "{\"providers\":[]}")
                                }))
    })
    public OidcProvidersResponse providers() {
        return new OidcProvidersResponse(properties.getProviders().entrySet().stream()
                .filter(entry -> entry.getValue().isConfigured())
                .map(entry -> new Provider(entry.getKey(), entry.getValue().getName()))
                .sorted(Comparator.comparing(Provider::key))
                .toList());
    }
}
