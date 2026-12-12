package io.github.natank25.backend.api.execution;

import io.github.natank25.backend.api.config.ApiRoutes;
import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.AuthService;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.execution.ExecutionDetail;
import io.github.natank25.backend.execution.ExecutionHistory;
import io.github.natank25.backend.execution.ExecutionSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("api")
public class ExecutionHistoryController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;
    private final ExecutionHistory executionHistory;

    public ExecutionHistoryController(AuthService authService, ExecutionHistory executionHistory) {
        this.authService = authService;
        this.executionHistory = executionHistory;
    }

    @GetMapping(value = ApiRoutes.WORKFLOW_EXECUTIONS, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "List a workflow's executions",
            description = "Returns runs of a workflow owned by the authenticated account, newest first.",
            tags = "Execution history",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Workflow runs",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = ExecutionListResponse.class))),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked access token"),
        @ApiResponse(responseCode = "403", description = "The account is disabled"),
        @ApiResponse(
                responseCode = "404",
                description = "Workflow not found or does not belong to the authenticated account",
                content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
    })
    public ResponseEntity<ExecutionListResponse> listForWorkflow(
            @PathVariable UUID workflowId,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        User user = authService.currentUser(bearerToken(authorization));
        List<ExecutionSummary> executions = executionHistory.listForWorkflow(user.getId(), workflowId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new ExecutionListResponse(executions));
    }

    @GetMapping(value = ApiRoutes.EXECUTION, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Read an execution",
            description = "Returns an execution's status, errors, and recorded step inputs and results.",
            tags = "Execution history",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Execution detail and step results",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = ExecutionDetail.class))),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked access token"),
        @ApiResponse(responseCode = "403", description = "The account is disabled"),
        @ApiResponse(
                responseCode = "404",
                description = "Execution not found or does not belong to the authenticated account",
                content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
    })
    public ResponseEntity<ExecutionDetail> get(
            @PathVariable UUID executionId,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        User user = authService.currentUser(bearerToken(authorization));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(executionHistory.get(user.getId(), executionId));
    }

    private static String bearerToken(String authorization) {
        if (authorization == null
                || !authorization.startsWith(BEARER_PREFIX)
                || authorization.length() == BEARER_PREFIX.length()) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "A valid Bearer token is required");
        }
        return authorization.substring(BEARER_PREFIX.length());
    }

    @Schema(description = "Runs of a workflow, newest first")
    public record ExecutionListResponse(List<ExecutionSummary> executions) {}
}
