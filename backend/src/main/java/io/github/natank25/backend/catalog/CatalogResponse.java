package io.github.natank25.backend.catalog;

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

    @Schema(description = "A service and its available workflow triggers and reactions")
    public record ServiceDefinition(
            @Schema(description = "Stable machine-readable service identifier", example = "google")
            String key,

            @Schema(description = "Display name", example = "Google")
            String name,

            @Schema(description = "What this service provides", example = "Google mail integration.")
            String description,

            @Schema(description = "Whether a user must connect an OAuth account", example = "true")
            boolean requiresOauth,

            @Schema(description = "Events that can start a workflow")
            List<CapabilityDefinition> triggers,

            @Schema(description = "Actions that a workflow can execute")
            List<CapabilityDefinition> reactions) {}

    @Schema(description = "A workflow capability and the parameters needed to configure it")
    public record CapabilityDefinition(
            @Schema(description = "Stable machine-readable capability identifier", example = "google.mail_received")
            String key,

            @Schema(description = "Display name", example = "Mail received")
            String name,

            @Schema(description = "What the workflow node does")
            String description,

            @Schema(description = "Configuration fields required for this capability")
            List<ParameterDefinition> parameters) {}

    @Schema(description = "A configurable capability parameter")
    public record ParameterDefinition(
            @Schema(description = "Stable parameter key", example = "subject")
            String key,

            @Schema(description = "Display name", example = "Subject")
            String name,

            @Schema(description = "Expected value type, such as `string` or `any`", example = "string")
            String type,

            @Schema(description = "Whether this parameter must be set", example = "false")
            boolean required,

            @Schema(description = "How this parameter is used", example = "Filter by subject text.")
            String description) {}
}
