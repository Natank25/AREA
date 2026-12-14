package io.github.natank25.backend.connectors;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A field of a capability's output, which later steps read with {@code {{ nodeKey.field }}}. It describes
 * the output; saving a workflow does not yet check references against it.
 */
@Schema(description = "A field of a capability's output, readable by later steps")
public record OutputDefinition(
        @Schema(description = "Output field key, used as `{{ nodeKey.key }}`", example = "firedAt")
        String key,

        @Schema(description = "Display name", example = "Fired at")
        String name,

        @Schema(description = "Value type, such as `string` or `boolean`", example = "string")
        String type,

        @Schema(description = "What this field contains", example = "When the trigger fired, as an ISO-8601 instant.")
        String description) {}
