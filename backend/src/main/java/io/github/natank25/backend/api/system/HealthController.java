package io.github.natank25.backend.api.system;

import io.github.natank25.backend.api.config.ApiRoutes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.boot.health.actuate.endpoint.HealthDescriptor;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("api")
public class HealthController {

    private final HealthEndpoint healthEndpoint;

    public HealthController(HealthEndpoint healthEndpoint) {
        this.healthEndpoint = healthEndpoint;
    }

    @GetMapping(value = ApiRoutes.HEALTH, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Check API health", description = """
        Returns only the aggregate health status. Component names, database details and other
        diagnostic information are deliberately omitted from this public endpoint.
        """, tags = "System")
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "The API is healthy",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = HealthResponse.class),
                                examples = @ExampleObject(value = "{\"status\":\"UP\"}"))),
        @ApiResponse(
                responseCode = "503",
                description = "The API or one of its required components is not healthy",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = HealthResponse.class),
                                examples = @ExampleObject(value = "{\"status\":\"DOWN\"}")))
    })
    public ResponseEntity<HealthResponse> health() {
        HealthDescriptor health = healthEndpoint.health();
        String status = health.getStatus().getCode();
        HttpStatus httpStatus = "UP".equals(status) ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(httpStatus).body(new HealthResponse(status));
    }
}
