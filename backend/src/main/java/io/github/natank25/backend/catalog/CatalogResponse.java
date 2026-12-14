package io.github.natank25.backend.catalog;

import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Available services and workflow node definitions")
public record CatalogResponse(
        @Schema(description = "Enabled service integrations and their workflow nodes")
        List<ServiceDefinition> services,

        @Schema(description = "Reusable conditional nodes; each selects a true or false branch")
        List<CapabilityDefinition> conditions,

        @Schema(description = "Available iteration nodes; empty while loops are not implemented")
        List<CapabilityDefinition> loops) {

    @Schema(description = "A service and its available workflow actions and reactions")
    public record ServiceDefinition(
            @Schema(description = "Stable machine-readable service identifier", example = "google")
            String key,

            @Schema(description = "Display name", example = "Google")
            String name,

            @Schema(description = "What this service provides", example = "Google account connection.")
            String description,

            @Schema(description = "Whether a user must connect an OAuth account", example = "true")
            boolean requiresOauth,

            @Schema(description = "Events that can start a workflow")
            List<CapabilityDefinition> actions,

            @Schema(description = "Actions that a workflow can execute")
            List<CapabilityDefinition> reactions) {}
}
