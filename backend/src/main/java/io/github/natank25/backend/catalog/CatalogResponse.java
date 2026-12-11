package io.github.natank25.backend.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Available services and workflow node definitions")
public record CatalogResponse(
        List<ServiceDefinition> services, List<CapabilityDefinition> conditions, List<CapabilityDefinition> loops) {

    @Schema(description = "A service and its available workflow triggers and reactions")
    public record ServiceDefinition(
            String key,
            String name,
            String description,
            boolean requiresOauth,
            List<CapabilityDefinition> triggers,
            List<CapabilityDefinition> reactions) {}

    @Schema(description = "A workflow capability and the parameters needed to configure it")
    public record CapabilityDefinition(
            String key, String name, String description, List<ParameterDefinition> parameters) {}

    @Schema(description = "A configurable capability parameter")
    public record ParameterDefinition(String key, String name, String type, boolean required, String description) {}
}
