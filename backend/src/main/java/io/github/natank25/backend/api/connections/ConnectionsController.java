package io.github.natank25.backend.api.connections;

import io.github.natank25.backend.api.config.ApiRoutes;
import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.AuthService;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.connections.ServiceConnection;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("api")
public class ConnectionsController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;
    private final ServiceConnectionRepository connectionRepository;

    public ConnectionsController(AuthService authService, ServiceConnectionRepository connectionRepository) {
        this.authService = authService;
        this.connectionRepository = connectionRepository;
    }

    @GetMapping(value = ApiRoutes.CONNECTIONS, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "List connected services",
            description = """
                Returns the connected services belonging to the account authenticated by
                the supplied active AREA access token. Results are ordered by service key.
                Credential tokens and other secrets are never included. Returns an empty
                list when the account has no connections; the response is not cached.
                """,
            tags = "Connections",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "The current user's connected services",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = ConnectionsResponse.class),
                                examples = @ExampleObject(name = "Connected services", value = """
                                    {
                                      "connections": [
                                        {
                                          "serviceKey": "google",
                                          "status": "active",
                                          "scopes": ["gmail.readonly"],
                                          "expiresAt": "2026-12-31T12:00:00Z"
                                        }
                                      ]
                                    }
                                    """))),
        @ApiResponse(
                responseCode = "401",
                description = "Missing, invalid, expired or revoked access token",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                examples = @ExampleObject(value = """
                                    {
                                      "type": "about:blank",
                                      "title": "Unauthorized",
                                      "status": 401,
                                      "detail": "Invalid or expired session"
                                    }
                                    """))),
        @ApiResponse(
                responseCode = "403",
                description = "The account is disabled",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                examples = @ExampleObject(value = """
                                    {
                                      "type": "about:blank",
                                      "title": "Forbidden",
                                      "status": 403,
                                      "detail": "This account is disabled"
                                    }
                                    """)))
    })
    public ResponseEntity<ConnectionsResponse> connections(
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        User user = authService.currentUser(bearerToken(authorization));
        List<ConnectionResponse> connections =
                connectionRepository.findAllByUserIdOrderByServiceKeyAsc(user.getId()).stream()
                        .map(ConnectionResponse::from)
                        .toList();
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .body(new ConnectionsResponse(connections));
    }

    private static String bearerToken(String authorization) {
        if (authorization == null
                || !authorization.startsWith(BEARER_PREFIX)
                || authorization.length() == BEARER_PREFIX.length()) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "A valid ****** is required");
        }
        return authorization.substring(BEARER_PREFIX.length());
    }

    @Schema(description = "Connected services for the authenticated account")
    public record ConnectionsResponse(List<ConnectionResponse> connections) {}

    @Schema(description = "Public connection details; credential tokens are never returned")
    public record ConnectionResponse(
            @Schema(description = "Stable service identifier", example = "google")
            String serviceKey,

            @Schema(description = "Current connection status", example = "active")
            String status,

            @Schema(description = "Granted permission scopes", example = "[\"gmail.readonly\"]")
            List<String> scopes,

            @Schema(description = "Credential expiration time, or null when it does not expire")
            Instant expiresAt) {

        private static ConnectionResponse from(ServiceConnection connection) {
            return new ConnectionResponse(
                    connection.getServiceKey(),
                    connection.getStatus().name().toLowerCase(Locale.ROOT),
                    List.copyOf(connection.getScopes()),
                    connection.getExpiresAt());
        }
    }
}
