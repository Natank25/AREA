package io.github.natank25.backend.api.system;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Aggregate API health status without component details")
public record HealthResponse(
        @Schema(
                description = "Aggregate health status; only `UP` maps to HTTP 200",
                example = "UP",
                allowableValues = {"UP", "DOWN", "OUT_OF_SERVICE", "UNKNOWN"},
                requiredMode = Schema.RequiredMode.REQUIRED)
        String status) {}
