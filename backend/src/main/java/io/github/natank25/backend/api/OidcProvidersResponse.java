package io.github.natank25.backend.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "OIDC providers configured for sign-in")
public record OidcProvidersResponse(List<Provider> providers) {

    @Schema(description = "Public information about a configured OIDC provider")
    public record Provider(String key, String name) {}
}
