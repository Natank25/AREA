package io.github.natank25.backend.api.admin;

import io.github.natank25.backend.admin.AdminService;
import io.github.natank25.backend.admin.AuditEvent;
import io.github.natank25.backend.api.config.ApiRoutes;
import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.AuthService;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.catalog.CatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("api")
public class AdminController {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final int MAX_PAGE_SIZE = 100;

    private final AuthService authService;
    private final AdminService adminService;

    public AdminController(AuthService authService, AdminService adminService) {
        this.authService = authService;
        this.adminService = adminService;
    }

    @GetMapping(value = ApiRoutes.ADMIN_USERS, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "List users",
            description = """
                Returns account metadata without password hashes, sessions, access tokens or service credentials.
                Requires an authenticated administrator.
                """,
            tags = "Administration",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Account metadata",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = UsersResponse.class))),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked access token"),
        @ApiResponse(responseCode = "403", description = "Administrator privileges are required")
    })
    public ResponseEntity<UsersResponse> users(
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        requireAdministrator(authorization);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new UsersResponse(
                        adminService.users().stream().map(UserResponse::from).toList()));
    }

    @PatchMapping(
            value = ApiRoutes.ADMIN_USER,
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Disable or re-enable a user",
            description = "Changes account availability. Only the disabled state is returned or audited.",
            tags = "Administration",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Account state updated"),
        @ApiResponse(responseCode = "400", description = "Invalid request"),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked access token"),
        @ApiResponse(responseCode = "403", description = "Administrator privileges are required"),
        @ApiResponse(responseCode = "404", description = "User not found")
    })
    public ResponseEntity<UserResponse> setUserDisabled(
            @PathVariable UUID userId,
            @Valid @RequestBody DisabledRequest request,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        User actor = requireAdministrator(authorization);
        return ResponseEntity.ok()
                .body(UserResponse.from(adminService.setUserDisabled(actor.getId(), userId, request.disabled())));
    }

    @GetMapping(value = ApiRoutes.ADMIN_SERVICES, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "List configured services",
            description =
                    "Returns service identifiers, OAuth requirements and availability; no credentials are exposed.",
            tags = "Administration",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Configured service status",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = ServicesResponse.class))),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked access token"),
        @ApiResponse(responseCode = "403", description = "Administrator privileges are required")
    })
    public ResponseEntity<ServicesResponse> services(
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        requireAdministrator(authorization);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new ServicesResponse(adminService.services().stream()
                        .map(ServiceResponse::from)
                        .toList()));
    }

    @PatchMapping(
            value = ApiRoutes.ADMIN_SERVICE,
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Disable or re-enable a service",
            description = "Changes service availability for workflow activation and event processing.",
            tags = "Administration",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Service state updated"),
        @ApiResponse(responseCode = "400", description = "Invalid request"),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked access token"),
        @ApiResponse(responseCode = "403", description = "Administrator privileges are required"),
        @ApiResponse(responseCode = "404", description = "Service not found")
    })
    public ResponseEntity<ServiceResponse> setServiceDisabled(
            @PathVariable String serviceId,
            @Valid @RequestBody DisabledRequest request,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        User actor = requireAdministrator(authorization);
        return ResponseEntity.ok()
                .body(ServiceResponse.from(
                        adminService.setServiceDisabled(actor.getId(), serviceId, request.disabled())));
    }

    @GetMapping(value = ApiRoutes.ADMIN_AUDIT_EVENTS, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "List administrative audit events",
            description =
                    "Returns newest audit records first. Results are paginated and contain administrative metadata.",
            tags = "Administration",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Audit event page",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = AuditEventsResponse.class))),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked access token"),
        @ApiResponse(responseCode = "403", description = "Administrator privileges are required")
    })
    public ResponseEntity<AuditEventsResponse> auditEvents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        requireAdministrator(authorization);
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST, "page must be non-negative and size must be between 1 and 100");
        }
        Page<AuditEvent> events = adminService.auditEvents(PageRequest.of(page, size));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new AuditEventsResponse(
                        events.getContent().stream()
                                .map(AuditEventResponse::from)
                                .toList(),
                        events.getNumber(),
                        events.getSize(),
                        events.getTotalElements(),
                        events.getTotalPages()));
    }

    private User requireAdministrator(String authorization) {
        User user = authService.currentUser(bearerToken(authorization));
        if (!user.isAdmin()) {
            throw new AuthException(HttpStatus.FORBIDDEN, "Administrator privileges are required");
        }
        return user;
    }

    private static String bearerToken(String authorization) {
        if (authorization == null
                || !authorization.startsWith(BEARER_PREFIX)
                || authorization.length() == BEARER_PREFIX.length()) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "A valid Bearer token is required");
        }
        return authorization.substring(BEARER_PREFIX.length());
    }

    @Schema(description = "User account information safe for administrative inspection")
    public record UsersResponse(List<UserResponse> users) {}

    @Schema(description = "Account metadata; credentials and sessions are never included")
    public record UserResponse(
            UUID id,
            String username,
            String email,
            boolean admin,
            boolean disabled,
            Instant createdAt,
            Instant updatedAt) {

        static UserResponse from(User user) {
            return new UserResponse(
                    user.getId(),
                    user.getUsername(),
                    user.getEmail(),
                    user.isAdmin(),
                    user.getDisabledAt() != null,
                    user.getCreatedAt(),
                    user.getUpdatedAt());
        }
    }

    @Schema(description = "Request to set an account or service's disabled state")
    public record DisabledRequest(@NotNull Boolean disabled) {}

    @Schema(description = "Configured services")
    public record ServicesResponse(List<ServiceResponse> services) {}

    @Schema(description = "Service status without credentials")
    public record ServiceResponse(String key, boolean requiresOauth, boolean disabled, Instant createdAt) {

        static ServiceResponse from(CatalogService service) {
            return new ServiceResponse(
                    service.getKey(),
                    service.isRequiresOauth(),
                    service.getDisabledAt() != null,
                    service.getCreatedAt());
        }
    }

    @Schema(description = "A page of administrative audit events")
    public record AuditEventsResponse(
            List<AuditEventResponse> events, int page, int size, long totalElements, int totalPages) {}

    @Schema(description = "Administrative change record")
    public record AuditEventResponse(
            UUID id,
            UUID actorId,
            String action,
            String targetType,
            String targetId,
            Map<String, Object> details,
            Instant createdAt) {

        static AuditEventResponse from(AuditEvent event) {
            return new AuditEventResponse(
                    event.getId(),
                    event.getActorId(),
                    event.getAction(),
                    event.getTargetType(),
                    event.getTargetId(),
                    event.getDetails(),
                    event.getCreatedAt());
        }
    }
}
