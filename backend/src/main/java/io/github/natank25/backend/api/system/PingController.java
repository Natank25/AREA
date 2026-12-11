package io.github.natank25.backend.api.system;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Profile("api")
public class PingController {

    @GetMapping(value = "/ping", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Check that the API is reachable",
            description = "Lightweight public liveness check that confirms the API process can serve requests.",
            tags = "System")
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "The API is reachable",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = PingResponse.class),
                                examples = @ExampleObject(value = "{\"status\":\"ok\"}")))
    })
    public PingResponse ping() {
        return PingResponse.ok();
    }
}
