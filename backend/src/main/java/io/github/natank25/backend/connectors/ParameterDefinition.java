package io.github.natank25.backend.connectors;

import io.swagger.v3.oas.annotations.media.Schema;

/** A configuration field of a capability: one key of a node's {@code config}. */
@Schema(description = "A configurable capability parameter")
public record ParameterDefinition(
        @Schema(description = "Stable parameter key", example = "every")
        String key,

        @Schema(description = "Display name", example = "Interval")
        String name,

        @Schema(description = "Expected value type, such as `string` or `boolean`", example = "string")
        String type,

        @Schema(description = "Whether this parameter must be set", example = "false")
        boolean required,

        @Schema(
                description = "How this parameter is used",
                example = "ISO-8601 duration of at least one second, such as PT1H.")
        String description) {

    public static ParameterDefinition required(String key, String name, String type, String description) {
        return new ParameterDefinition(key, name, type, true, description);
    }

    public static ParameterDefinition optional(String key, String name, String type, String description) {
        return new ParameterDefinition(key, name, type, false, description);
    }
}
