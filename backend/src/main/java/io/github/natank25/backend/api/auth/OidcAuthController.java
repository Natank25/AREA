package io.github.natank25.backend.api.auth;

import io.github.natank25.backend.api.config.ApiRoutes;
import io.github.natank25.backend.auth.AuthException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@Profile("api")
public class OidcAuthController {

    private final ClientRegistrationRepository clientRegistrations;

    public OidcAuthController(ClientRegistrationRepository clientRegistrations) {
        this.clientRegistrations = clientRegistrations;
    }

    @GetMapping(value = ApiRoutes.OIDC_LOGIN, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Start OIDC sign-in", description = """
        Redirects the browser to the configured identity provider's authorization flow.
        The provider must be configured on the server. Spring Security generates and
        verifies the OAuth state value before accepting the callback.
        """, tags = "Authentication")
    @ApiResponses({
        @ApiResponse(responseCode = "302", description = "Redirect to the identity provider"),
        @ApiResponse(
                responseCode = "404",
                description = "Provider is not configured",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                examples = @ExampleObject(value = """
                                    {
                                      "type": "about:blank",
                                      "title": "Not Found",
                                      "status": 404,
                                      "detail": "OIDC provider is not configured"
                                    }
                                    """)))
    })
    public ResponseEntity<Void> login(@PathVariable String provider) {
        ClientRegistration registration = clientRegistrations.findByRegistrationId(provider);
        if (registration == null) {
            throw new AuthException(HttpStatus.NOT_FOUND, "OIDC provider is not configured");
        }
        String location = UriComponentsBuilder.fromPath("/oauth2/authorization/{provider}")
                .buildAndExpand(registration.getRegistrationId())
                .toUriString();
        return ResponseEntity.status(HttpStatus.FOUND)
                .header("Location", location)
                .build();
    }

    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "OIDC authentication completed; response body matches the local login response"),
        @ApiResponse(
                responseCode = "401",
                description = "The provider rejected the sign-in or the OIDC response was invalid",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                examples = @ExampleObject(value = """
                                    {
                                      "type": "about:blank",
                                      "title": "Unauthorized",
                                      "status": 401,
                                      "detail": "OIDC sign-in failed"
                                    }
                                    """)))
    })
    @Operation(summary = "OIDC callback", description = """
        Provider callback endpoint. The authorization-code exchange and OIDC state,
        nonce and ID-token validation are handled by Spring Security. On success, the
        API returns a local 30-day Bearer session; provider tokens are not returned.
        """, tags = "Authentication")
    @GetMapping(value = "/api/v1/auth/oidc/{provider}/callback", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> callbackHandledBySecurityFilter() {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
    }
}
