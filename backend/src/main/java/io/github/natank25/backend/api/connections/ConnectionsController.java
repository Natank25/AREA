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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("api")
public class ConnectionsController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;
    private final ServiceConnectionRepository connectionRepository;
    private final ConnectionOAuthService connectionOAuthService;

    public ConnectionsController(
            AuthService authService,
            ServiceConnectionRepository connectionRepository,
            ConnectionOAuthService connectionOAuthService) {
        this.authService = authService;
        this.connectionRepository = connectionRepository;
        this.connectionOAuthService = connectionOAuthService;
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

    @GetMapping(value = ApiRoutes.CONNECTION_AUTHORIZE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Start authorization for a connected service",
            description = """
                Requires an active AREA Bearer token and redirects to the OAuth provider
                configured for this service. A one-time state value and PKCE challenge
                protect the callback. OAuth credentials and provider tokens are not exposed.
                """,
            tags = "Connections",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "302",
                description = "Redirect to the service provider",
                headers =
                        @io.swagger.v3.oas.annotations.headers.Header(
                                name = "Location",
                                description = "Provider authorization URL")),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked AREA access token"),
        @ApiResponse(
                responseCode = "404",
                description = "Service or OAuth configuration is unavailable",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                examples = @ExampleObject(value = """
                                    {
                                      "type": "about:blank",
                                      "title": "Not Found",
                                      "status": 404,
                                      "detail": "OAuth authorization is not configured for this service"
                                    }
                                    """)))
    })
    public ResponseEntity<Void> authorize(
            @PathVariable String service,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        User user = authService.currentUser(bearerToken(authorization));
        ConnectionOAuthService.ConnectionAuthorization request = connectionOAuthService.start(user.getId(), service);
        return ResponseEntity.status(HttpStatus.FOUND)
                .header("Location", request.location())
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .build();
    }

    @GetMapping(value = ApiRoutes.CONNECTION_CALLBACK, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Complete service authorization", description = """
        Provider callback. The OAuth state is validated and consumed once, then the
        authorization code is exchanged using PKCE. The service connection is saved
        with encrypted credentials; only non-secret connection details are returned.
        """, tags = "Connections")
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Service authorized",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = ConnectionResponse.class),
                                examples = @ExampleObject(value = """
                                    {
                                      "serviceKey": "google",
                                      "status": "active",
                                      "scopes": ["gmail.readonly"],
                                      "expiresAt": "2026-12-31T12:00:00Z"
                                    }
                                    """))),
        @ApiResponse(
                responseCode = "400",
                description = "Invalid state, expired authorization or provider cancellation"),
        @ApiResponse(responseCode = "502", description = "The provider token exchange failed")
    })
    public ResponseEntity<ConnectionResponse> callback(
            @PathVariable String service,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {
        ServiceConnection connection = connectionOAuthService.complete(service, code, state, error);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .body(ConnectionResponse.from(connection));
    }

    @DeleteMapping(ApiRoutes.CONNECTION)
    @Operation(
            summary = "Disconnect a service",
            description = """
                Removes the connected service and its stored credentials for the
                authenticated account. Repeating the request is safe and still returns
                success. A connection belonging to another account is never affected.
                """,
            tags = "Connections",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Connection removed, or was not present"),
        @ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked AREA access token"),
        @ApiResponse(responseCode = "403", description = "The account is disabled")
    })
    public ResponseEntity<Void> disconnect(
            @PathVariable String service,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        User user = authService.currentUser(bearerToken(authorization));
        connectionRepository.deleteByUserIdAndServiceKey(user.getId(), service);
        return ResponseEntity.noContent().build();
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

        static ConnectionResponse from(ServiceConnection connection) {
            return new ConnectionResponse(
                    connection.getServiceKey(),
                    connection.getStatus().name().toLowerCase(Locale.ROOT),
                    List.copyOf(connection.getScopes()),
                    connection.getExpiresAt());
        }
    }
}
