package io.github.natank25.backend.connectors;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** How the catalog describes a capability: what it does, the config it takes and the output it gives. */
@Schema(description = "A workflow capability, the parameters needed to configure it and the output it gives")
public record CapabilityDefinition(
        @Schema(description = "Stable machine-readable capability identifier", example = "timer.every")
        String key,

        @Schema(description = "Display name", example = "Interval elapsed")
        String name,

        @Schema(description = "What the workflow node does") String description,

        @Schema(description = "Configuration fields required for this capability")
        List<ParameterDefinition> parameters,

        @Schema(description = "Fields of the node's output that later steps can reference")
        List<OutputDefinition> outputs,

        @Schema(
                description = "Whether the output may hold other fields than `outputs`, such as the input "
                        + "posted to start a manual workflow",
                example = "false")
        boolean dynamicOutputs,

        @Schema(description = "Service category used to group related capabilities", example = "deezer")
        String category,

        @Schema(
                description = "Workflow capability kind",
                example = "action",
                allowableValues = {"action", "reaction", "condition", "loop"})
        String type,

        @Schema(description = "Search and filtering labels", example = "[\"music\", \"automation\"]")
        List<String> tags,

        @Schema(
                description = "Whether `POST /api/v1/reactions/{key}/dry-run` can show what the node would send, "
                        + "without sending it",
                example = "false")
        boolean dryRun) {

    public CapabilityDefinition {
        parameters = List.copyOf(parameters);
        outputs = List.copyOf(outputs);
        tags = List.copyOf(tags);
    }

    /** A capability with tags; category and type are filled in by the catalog registry. */
    public CapabilityDefinition(
            String key,
            String name,
            String description,
            List<ParameterDefinition> parameters,
            List<OutputDefinition> outputs,
            List<String> tags) {
        this(key, name, description, parameters, outputs, false, null, null, tags, false);
    }

    /** A capability whose output has exactly the declared fields. */
    public CapabilityDefinition(
            String key,
            String name,
            String description,
            List<ParameterDefinition> parameters,
            List<OutputDefinition> outputs) {
        this(key, name, description, parameters, outputs, false, null, null, List.of(), false);
    }

    /** A capability whose output may include undeclared fields. */
    public CapabilityDefinition(
            String key,
            String name,
            String description,
            List<ParameterDefinition> parameters,
            List<OutputDefinition> outputs,
            boolean dynamicOutputs) {
        this(key, name, description, parameters, outputs, dynamicOutputs, null, null, List.of(), false);
    }

    /** A capability with undeclared output fields and search tags. */
    public CapabilityDefinition(
            String key,
            String name,
            String description,
            List<ParameterDefinition> parameters,
            List<OutputDefinition> outputs,
            boolean dynamicOutputs,
            List<String> tags) {
        this(key, name, description, parameters, outputs, dynamicOutputs, null, null, tags, false);
    }
}
