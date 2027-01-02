/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** ReactionDryRunController
 */

package io.github.natank25.backend.api.reaction;

import io.github.natank25.backend.api.auth.CurrentUser;
import io.github.natank25.backend.api.config.ApiRoutes;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.connectors.DryRunnable;
import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.StepException;
import io.github.natank25.backend.execution.RunnerRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Shows what a Reaction would send, without sending it. The builder calls it from the settings of a block. */
@RestController
@RequestMapping(ApiRoutes.V1 + "/reactions")
@Profile("api")
public class ReactionDryRunController {

    private final RunnerRegistry runners;

    public ReactionDryRunController(RunnerRegistry runners) {
        this.runners = runners;
    }

    @PostMapping("/{typeKey}/dry-run")
    @Operation(
            summary = "Dry run a reaction",
            description = """
                Returns what the reaction would send to its service for this config, and sends nothing.
                Only the reactions that the catalog marks with `dryRun` accept it. A reference such as
                `{{ start.message }}` stays as it is. A dry run uses no quota and no cache.
                """,
            tags = "Reactions",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "What the reaction would send")
    @ApiResponse(responseCode = "400", description = "The config is not valid, or the reaction has no dry run")
    @ApiResponse(responseCode = "404", description = "Unknown reaction type")
    @ApiResponse(responseCode = "502", description = "The service of the reaction cannot be reached")
    public DryRunResponse dryRun(
            @Parameter(
                            description = "Type of the reaction, from the catalog",
                            examples = {
                                @ExampleObject(name = "classify", value = "area.ai.classify"),
                                @ExampleObject(name = "summarize", value = "area.ai.summarize")
                            })
                    @PathVariable
                    String typeKey,
            @RequestBody DryRunRequest body,
            // Not read: it makes the route refuse a request without a Bearer token.
            @CurrentUser User user) {
        ReactionRunner reaction;
        try {
            reaction = runners.reaction(typeKey);
        } catch (StepException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown reaction type " + typeKey);
        }
        if (!(reaction instanceof DryRunnable dryRunnable)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, typeKey + " has no dry run");
        }
        try {
            return new DryRunResponse(dryRunnable.dryRun(body.config()));
        } catch (StepException exception) {
            HttpStatus status = exception.isRetryable() ? HttpStatus.BAD_GATEWAY : HttpStatus.BAD_REQUEST;
            throw new ResponseStatusException(status, exception.getMessage());
        }
    }

    @Schema(description = "The config of the node, as the builder has it")
    public record DryRunRequest(
            @Schema(description = "Parameter values of the node", example = "{\"text\": \"The server is down\"}")
            Map<String, Object> config) {}

    @Schema(description = "What the reaction would send to its service")
    public record DryRunResponse(
            @Schema(description = "The request, as the service of the reaction would receive it")
            Map<String, Object> request) {}
}
