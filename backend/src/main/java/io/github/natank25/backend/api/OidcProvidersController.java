package io.github.natank25.backend.api;

import io.github.natank25.backend.api.OidcProvidersResponse.Provider;
import io.swagger.v3.oas.annotations.Operation;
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
    @Operation(summary = "List configured OIDC providers without exposing credentials")
    public OidcProvidersResponse providers() {
        return new OidcProvidersResponse(properties.getProviders().entrySet().stream()
                .map(entry -> new Provider(entry.getKey(), entry.getValue().getName()))
                .sorted(Comparator.comparing(Provider::key))
                .toList());
    }
}
