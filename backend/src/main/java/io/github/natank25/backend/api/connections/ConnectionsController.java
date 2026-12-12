package io.github.natank25.backend.api.connections;

import io.github.natank25.backend.api.auth.CurrentUser;
import io.github.natank25.backend.api.config.ApiRoutes;
import io.github.natank25.backend.api.config.ClientRedirectUris;
import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.connections.ServiceConnection;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("api")
public class ConnectionsController {

    private final ServiceConnectionRepository connectionRepository;
    private final ConnectionOAuthService connectionOAuthService;
    private final ClientRedirectUris clientRedirectUris;

    public ConnectionsController(
            ServiceConnectionRepository connectionRepository,
            ConnectionOAuthService connectionOAuthService,
            ClientRedirectUris clientRedirectUris) {
        this.connectionRepository = connectionRepository;
        this.connectionOAuthService = connectionOAuthService;
        this.clientRedirectUris = clientRedirectUris;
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
    @ApiResponse(responseCode = "200", description = "The current user's connected services")
    public ResponseEntity<ConnectionsResponse> connections(@CurrentUser User user) {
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
                Returns the provider authorization URL for the client to open in a browser.
                A one-time state value and PKCE challenge protect the callback, which then sends
                the user back to `redirectUri` with a completion code to exchange. OAuth
                credentials and provider tokens are not exposed.
                """,
            tags = "Connections",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Provider authorization URL")
    @ApiResponse(responseCode = "400", description = "The redirect URI is not allowed")
    @ApiResponse(responseCode = "404", description = "Service or OAuth configuration is unavailable")
    public ResponseEntity<AuthorizationResponse> authorize(
            @PathVariable String service,
            @Parameter(
                            description = "Client address to return to; must be configured on the server. Defaults"
                                    + " to the first configured one.",
                            example = "area://oauth/done")
                    @RequestParam(required = false)
                    String redirectUri,
            @CurrentUser User user) {
        String clientRedirectUri = clientRedirectUris.resolve(redirectUri);
        ConnectionOAuthService.ConnectionAuthorization request =
                connectionOAuthService.start(user.getId(), service, clientRedirectUri);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .body(new AuthorizationResponse(request.location()));
    }

    @GetMapping(ApiRoutes.CONNECTION_CALLBACK)
    @Operation(summary = "Receive the provider's authorization", description = """
        Provider callback. The OAuth state is validated, but the connection is not attached
        yet: the browser that reaches this callback is not authenticated, so it cannot
        prove which account should receive the service. The user is sent back to the client
        that started the authorization with `service` and either a one-time `code`, which
        the client exchanges at `POST /api/v1/connections/{service}/exchange` within 60
        seconds, or an `error` code: `access_denied` or `invalid_request`.
        """, tags = "Connections")
    @ApiResponse(
            responseCode = "302",
            description = "Back to the client, with a completion code or an error in the query",
            headers = @Header(name = "Location", description = "Client redirect URI with the outcome"))
    @ApiResponse(
            responseCode = "400",
            description = "Unknown or already used state; there is no client to send the user back to")
    public ResponseEntity<Void> callback(
            @PathVariable String service,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error) {
        OAuthAuthorizationStateService.CallbackOutcome outcome = connectionOAuthService
                .callback(service, code, state, error)
                .orElseThrow(() -> new AuthException(HttpStatus.BAD_REQUEST, "Invalid or expired OAuth state"));
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("service", service);
        if (outcome.completionCode() != null) {
            parameters.put("code", outcome.completionCode());
        } else {
            parameters.put("error", outcome.error());
        }
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(
                        HttpHeaders.LOCATION,
                        ClientRedirectUris.withParameters(outcome.clientRedirectUri(), parameters))
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @PostMapping(
            value = ApiRoutes.CONNECTION_EXCHANGE,
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Complete service authorization",
            description = """
                Exchanges the one-time `code` that the callback sent to the client, then exchanges
                the provider's authorization code using PKCE and saves the connection with
                encrypted credentials. Only the account that started the authorization can
                complete it. A code expires after 60 seconds and can be used only once, even when
                the exchange fails.
                """,
            tags = "Connections",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponse(responseCode = "200", description = "Service connected")
    @ApiResponse(
            responseCode = "400",
            description = "The code is invalid, expired, already used or for another service")
    @ApiResponse(
            responseCode = "403",
            description = "The authorization was started by another account, or this account is disabled")
    @ApiResponse(responseCode = "404", description = "Service or OAuth configuration is unavailable")
    @ApiResponse(responseCode = "502", description = "The provider's token exchange failed")
    public ResponseEntity<ConnectionResponse> exchange(
            @PathVariable String service, @Valid @RequestBody CompletionCodeRequest request, @CurrentUser User user) {
        ServiceConnection connection = connectionOAuthService.exchange(user.getId(), service, request.code());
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
    @ApiResponse(responseCode = "204", description = "Connection removed, or was not present")
    public ResponseEntity<Void> disconnect(@PathVariable String service, @CurrentUser User user) {
        connectionRepository.deleteByUserIdAndServiceKey(user.getId(), service);
        return ResponseEntity.noContent().build();
    }

    @Schema(description = "Where to send the user to authorize the service")
    public record AuthorizationResponse(
            @Schema(
                    description = "Provider authorization URL to open in a browser",
                    example = "https://accounts.google.com/o/oauth2/v2/auth?response_type=code&client_id=…",
                    requiredMode = Schema.RequiredMode.REQUIRED)
            String authorizationUrl) {}

    @Schema(description = "Completion code that the callback sent to the client")
    public record CompletionCodeRequest(
            @Schema(description = "One-time completion code", requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank
            String code) {}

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
