package io.github.natank25.backend.api.workflow;

import io.github.natank25.backend.api.config.ApiRoutes;
import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.AuthService;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.workflow.NodeKind;
import io.github.natank25.backend.workflow.Workflow;
import io.github.natank25.backend.workflow.WorkflowCreationService;
import io.github.natank25.backend.workflow.WorkflowCreationService.NodeDefinition;
import io.github.natank25.backend.workflow.WorkflowCreationService.WorkflowDefinition;
import io.github.natank25.backend.workflow.WorkflowCreationService.WorkflowSummary;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("api")
public class WorkflowsController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;
    private final WorkflowCreationService workflowCreationService;

    public WorkflowsController(AuthService authService, WorkflowCreationService workflowCreationService) {
        this.authService = authService;
        this.workflowCreationService = workflowCreationService;
    }

    @PostMapping(
            value = ApiRoutes.WORKFLOWS,
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Create a workflow",
            description = """
                Creates a workflow for the authenticated account and saves its initial immutable
                version. The submitted definition must contain exactly one trigger, at least one
                reaction, and no more than one condition. Every node must be reachable from the
                trigger; condition branches may end without a successor but must not merge.
                """,
            tags = "Workflows",
            security = @SecurityRequirement(name = "bearerAuth"),
            requestBody =
                    @io.swagger.v3.oas.annotations.parameters.RequestBody(
                            required = true,
                            description = "Workflow name and complete initial node definition.",
                            content =
                                    @Content(
                                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                                            schema = @Schema(implementation = CreateWorkflowRequest.class),
                                            examples = @ExampleObject(name = "Manual notification", value = """
                                                {
                                                  "name": "Notify me",
                                                  "nodes": [
                                                    {
                                                      "key": "trigger",
                                                      "kind": "trigger",
                                                      "typeKey": "area.manual",
                                                      "config": {},
                                                      "nextNodeKey": "notify"
                                                    },
                                                    {
                                                      "key": "notify",
                                                      "kind": "reaction",
                                                      "typeKey": "area.notify",
                                                      "config": {"message": "Workflow started"}
                                                    }
                                                  ]
                                                }
                                                """))))
    @ApiResponses({
        @ApiResponse(
                responseCode = "201",
                description = "Workflow and its first version created",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = WorkflowCreatedResponse.class))),
        @ApiResponse(
                responseCode = "400",
                description = "Invalid request or workflow structure",
                content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE)),
        @ApiResponse(
                responseCode = "401",
                description = "Missing, invalid, expired or revoked access token",
                content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE)),
        @ApiResponse(
                responseCode = "403",
                description = "The account is disabled",
                content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE))
    })
    public ResponseEntity<WorkflowCreatedResponse> create(
            @Valid @RequestBody CreateWorkflowRequest request,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        User user = authService.currentUser(bearerToken(authorization));
        Workflow workflow =
                workflowCreationService.create(user.getId(), request.name(), nodeDefinitions(request.nodes()));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new WorkflowCreatedResponse(
                        workflow.getId(),
                        workflow.getName(),
                        workflow.isEnabled(),
                        workflow.getCurrentVersionId(),
                        1,
                        workflow.getCreatedAt(),
                        workflow.getUpdatedAt()));
    }

    @GetMapping(value = ApiRoutes.WORKFLOWS, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "List the current account's workflows",
            description = "Returns only workflows owned by the authenticated account, most recently updated first.",
            tags = "Workflows",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Workflows belonging to the current account",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = WorkflowListResponse.class))),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked access token"),
        @ApiResponse(responseCode = "403", description = "The account is disabled")
    })
    public ResponseEntity<WorkflowListResponse> list(
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        User user = authService.currentUser(bearerToken(authorization));
        List<WorkflowSummaryResponse> summaries = workflowCreationService.list(user.getId()).stream()
                .map(WorkflowsController::summary)
                .toList();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new WorkflowListResponse(summaries));
    }

    @GetMapping(value = ApiRoutes.WORKFLOW, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Read a workflow and its current definition",
            description = "Returns the requested workflow only when it belongs to the authenticated account.",
            tags = "Workflows",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Workflow and current immutable version",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = WorkflowDefinitionResponse.class))),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked access token"),
        @ApiResponse(responseCode = "403", description = "The account is disabled"),
        @ApiResponse(responseCode = "404", description = "Workflow not found")
    })
    public ResponseEntity<WorkflowDefinitionResponse> get(
            @PathVariable UUID workflowId,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        User user = authService.currentUser(bearerToken(authorization));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(definition(workflowCreationService.read(user.getId(), workflowId)));
    }

    @PutMapping(
            value = ApiRoutes.WORKFLOW,
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Update a workflow",
            description = """
                Validates and saves the complete replacement definition as a new immutable version.
                Existing executions keep using the version with which they started.
                """,
            tags = "Workflows",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Workflow updated",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = WorkflowDefinitionResponse.class))),
        @ApiResponse(
                responseCode = "400",
                description = "Invalid request or workflow structure",
                content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE)),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked access token"),
        @ApiResponse(responseCode = "403", description = "The account is disabled"),
        @ApiResponse(responseCode = "404", description = "Workflow not found")
    })
    public ResponseEntity<WorkflowDefinitionResponse> update(
            @PathVariable UUID workflowId,
            @Valid @RequestBody CreateWorkflowRequest request,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        User user = authService.currentUser(bearerToken(authorization));
        WorkflowDefinition updated = workflowCreationService.update(
                user.getId(), workflowId, request.name(), nodeDefinitions(request.nodes()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(definition(updated));
    }

    @DeleteMapping(ApiRoutes.WORKFLOW)
    @Operation(
            summary = "Delete a workflow",
            description = "Deletes a workflow owned by the authenticated account and its dependent data.",
            tags = "Workflows",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Workflow deleted"),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked access token"),
        @ApiResponse(responseCode = "403", description = "The account is disabled"),
        @ApiResponse(responseCode = "404", description = "Workflow not found")
    })
    public ResponseEntity<Void> delete(
            @PathVariable UUID workflowId,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        User user = authService.currentUser(bearerToken(authorization));
        workflowCreationService.delete(user.getId(), workflowId);
        return ResponseEntity.noContent().build();
    }

    private static List<NodeDefinition> nodeDefinitions(List<WorkflowNodeRequest> nodes) {
        return nodes.stream()
                .map(node -> new NodeDefinition(
                        node.key(),
                        NodeKind.valueOf(node.kind().toUpperCase(java.util.Locale.ROOT)),
                        node.typeKey(),
                        node.config() == null ? Map.of() : node.config(),
                        node.nextNodeKey(),
                        node.trueNodeKey(),
                        node.falseNodeKey()))
                .toList();
    }

    private static WorkflowSummaryResponse summary(WorkflowSummary summary) {
        Workflow workflow = summary.workflow();
        return new WorkflowSummaryResponse(
                workflow.getId(),
                workflow.getName(),
                workflow.isEnabled(),
                workflow.getCurrentVersionId(),
                summary.version(),
                workflow.getCreatedAt(),
                workflow.getUpdatedAt());
    }

    private static WorkflowDefinitionResponse definition(WorkflowDefinition definition) {
        Workflow workflow = definition.workflow();
        return new WorkflowDefinitionResponse(
                workflow.getId(),
                workflow.getName(),
                workflow.isEnabled(),
                workflow.getCurrentVersionId(),
                definition.version(),
                workflow.getCreatedAt(),
                workflow.getUpdatedAt(),
                definition.nodes().stream()
                        .map(WorkflowsController::nodeResponse)
                        .toList());
    }

    private static WorkflowNodeResponse nodeResponse(NodeDefinition node) {
        return new WorkflowNodeResponse(
                node.key(),
                node.kind().name().toLowerCase(java.util.Locale.ROOT),
                node.typeKey(),
                node.config(),
                node.nextNodeKey(),
                node.trueNodeKey(),
                node.falseNodeKey());
    }

    private static String bearerToken(String authorization) {
        if (authorization == null
                || !authorization.startsWith(BEARER_PREFIX)
                || authorization.length() == BEARER_PREFIX.length()) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "A valid Bearer token is required");
        }
        return authorization.substring(BEARER_PREFIX.length());
    }

    @Schema(description = "Name and complete definition of a new workflow")
    public record CreateWorkflowRequest(
            @Schema(description = "Workflow name", example = "Notify me", minLength = 1, maxLength = 100)
            @NotBlank
            @Size(max = 100)
            String name,

            @NotEmpty @Valid List<@NotNull @Valid WorkflowNodeRequest> nodes) {}

    @Schema(description = "A trigger, reaction or condition in the workflow definition")
    public record WorkflowNodeRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]{0,63}$")
            String key,

            @NotBlank @Pattern(regexp = "trigger|condition|reaction")
            String kind,

            @NotBlank String typeKey,
            Map<String, Object> config,

            @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]{0,63}$")
            String nextNodeKey,

            @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]{0,63}$")
            String trueNodeKey,

            @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]{0,63}$")
            String falseNodeKey) {}

    @Schema(description = "Summary of the created workflow")
    public record WorkflowCreatedResponse(
            UUID id,
            String name,
            boolean enabled,
            UUID currentVersionId,
            int version,
            Instant createdAt,
            Instant updatedAt) {}

    @Schema(description = "Workflows owned by the authenticated account")
    public record WorkflowListResponse(List<WorkflowSummaryResponse> workflows) {}

    @Schema(description = "Workflow details and its current definition")
    public record WorkflowDefinitionResponse(
            UUID id,
            String name,
            boolean enabled,
            UUID currentVersionId,
            int version,
            Instant createdAt,
            Instant updatedAt,
            List<WorkflowNodeResponse> nodes) {}

    @Schema(description = "Workflow summary")
    public record WorkflowSummaryResponse(
            UUID id,
            String name,
            boolean enabled,
            UUID currentVersionId,
            int version,
            Instant createdAt,
            Instant updatedAt) {}

    @Schema(description = "Workflow node and its successor configuration")
    public record WorkflowNodeResponse(
            String key,
            String kind,
            String typeKey,
            Map<String, Object> config,
            String nextNodeKey,
            String trueNodeKey,
            String falseNodeKey) {}
}
