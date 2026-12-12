package io.github.natank25.backend.api.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "OIDC providers configured for sign-in")
public record OidcProvidersResponse(
        @Schema(description = "Providers sorted by their stable key; empty if none are configured")
        List<Provider> providers) {

    @Schema(description = "Public information about a configured OIDC provider")
    public record Provider(
            @Schema(description = "Stable provider identifier used by sign-in routes", example = "google")
            String key,

            @Schema(description = "Human-readable provider name", example = "Google")
            String name) {}
}
