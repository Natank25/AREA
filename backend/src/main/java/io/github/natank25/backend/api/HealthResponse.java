package io.github.natank25.backend.api;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Aggregate API health status without component details")
public record HealthResponse(
        @Schema(description = "Aggregate health status", example = "UP", requiredMode = Schema.RequiredMode.REQUIRED)
        String status) {}
