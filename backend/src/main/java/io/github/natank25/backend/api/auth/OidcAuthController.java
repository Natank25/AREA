package io.github.natank25.backend.api.auth;

import io.github.natank25.backend.api.config.ApiRoutes;
import io.github.natank25.backend.api.config.ClientRedirectUris;
import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@Profile("api")
public class OidcAuthController {

    /**
     * Session attribute holding the client to send the user back to. Spring Security keeps the OIDC state and nonce in
     * the same session, so the callback only reaches this value from the browser that started the sign-in.
     */
    static final String CLIENT_REDIRECT_URI_SESSION_ATTRIBUTE =
            OidcAuthController.class.getName() + ".CLIENT_REDIRECT_URI";

    private final ClientRegistrationRepository clientRegistrations;
    private final ClientRedirectUris clientRedirectUris;
    private final AuthService authService;

    public OidcAuthController(
            ClientRegistrationRepository clientRegistrations,
            ClientRedirectUris clientRedirectUris,
            AuthService authService) {
        this.clientRegistrations = clientRegistrations;
        this.clientRedirectUris = clientRedirectUris;
        this.authService = authService;
    }

    @GetMapping(ApiRoutes.OIDC_LOGIN)
    @Operation(summary = "Start OIDC sign-in", description = """
        Redirects the browser to the configured identity provider's authorization flow.
        The provider must be configured on the server. Spring Security generates and
        verifies the OAuth state value before accepting the callback, which then sends
        the user back to `redirectUri` with a one-time `code` to exchange for a session.
        """, tags = "Authentication")
    @ApiResponse(
            responseCode = "302",
            description = "Redirect to the identity provider",
            headers = @Header(name = "Location", description = "Identity provider authorization flow"))
    @ApiResponse(responseCode = "400", description = "The redirect URI is not allowed")
    @ApiResponse(responseCode = "404", description = "Provider is not configured")
    public ResponseEntity<Void> login(
            @PathVariable String provider,
            @Parameter(
                            description = "Client address to return to; must be configured on the server. Defaults"
                                    + " to the first configured one.",
                            example = "area://oauth/done")
                    @RequestParam(required = false)
                    String redirectUri,
            HttpServletRequest request) {
        ClientRegistration registration = clientRegistrations.findByRegistrationId(provider);
        if (registration == null) {
            throw new AuthException(HttpStatus.NOT_FOUND, "OIDC provider is not configured");
        }
        request.getSession()
                .setAttribute(CLIENT_REDIRECT_URI_SESSION_ATTRIBUTE, clientRedirectUris.resolve(redirectUri));
        String location = UriComponentsBuilder.fromPath("/oauth2/authorization/{provider}")
                .buildAndExpand(registration.getRegistrationId())
                .toUriString();
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, location)
                .build();
    }

    @Operation(summary = "OIDC callback", description = """
        Provider callback endpoint. The authorization-code exchange and OIDC state,
        nonce and ID-token validation are handled by Spring Security. The user is then
        sent back to the client that started the sign-in, with either a one-time `code`
        to exchange at `POST /api/v1/auth/oidc/exchange` or an `error` code:
        `access_denied` or `account_disabled`. Neither tokens nor provider tokens
        appear in the redirect.
        """, tags = "Authentication")
    @ApiResponse(
            responseCode = "302",
            description = "Back to the client, with a sign-in code or an error in the query",
            headers = @Header(name = "Location", description = "Client redirect URI with the outcome"))
    @ApiResponse(
            responseCode = "401",
            description = "The sign-in failed and was not started from a client to send the user back to")
    @GetMapping(ApiRoutes.OIDC_CALLBACK)
    public ResponseEntity<Void> callbackHandledBySecurityFilter() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }

    @PostMapping(
            value = ApiRoutes.OIDC_EXCHANGE,
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Exchange an OIDC sign-in code for a session", description = """
        Exchanges the one-time `code` returned to the client after an OIDC sign-in for a
        30-day Bearer session. A code expires after 60 seconds and can be used only once.
        """, tags = "Authentication")
    @ApiResponse(responseCode = "200", description = "Signed in")
    @ApiResponse(responseCode = "400", description = "The code is invalid, expired or already used")
    @ApiResponse(responseCode = "403", description = "The account is disabled")
    public ResponseEntity<AuthController.LoginResponse> exchange(@Valid @RequestBody CodeExchangeRequest request) {
        AuthController.LoginResponse body =
                AuthController.LoginResponse.from(authService.exchangeOidcLoginCode(request.code()));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .body(body);
    }

    @Schema(description = "One-time code returned to the client after an OIDC sign-in")
    public record CodeExchangeRequest(
            @Schema(
                    description = "The `code` query parameter of the client redirect",
                    example = "Zk3n…",
                    requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank
            String code) {}
}
