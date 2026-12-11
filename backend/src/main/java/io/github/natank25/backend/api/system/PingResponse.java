package io.github.natank25.backend.api.system;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Liveness response of the public API")
public record PingResponse(
        @Schema(
                description = "Always `ok` when the API can serve the request",
                example = "ok",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String status) {

    static PingResponse ok() {
        return new PingResponse("ok");
    }
}
