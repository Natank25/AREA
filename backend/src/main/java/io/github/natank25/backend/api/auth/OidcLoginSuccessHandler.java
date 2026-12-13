package io.github.natank25.backend.api.auth;

import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Sends the user back to the client with a one-time sign-in code, never with the access token itself, which would
 * otherwise end up in browser history, logs and Referer headers.
 */
@Component
@Profile("api")
public class OidcLoginSuccessHandler implements AuthenticationSuccessHandler {

    private final AuthService authService;
    private final JsonMapper jsonMapper;

    public OidcLoginSuccessHandler(AuthService authService, JsonMapper jsonMapper) {
        this.authService = authService;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void onAuthenticationSuccess(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull Authentication authentication)
            throws IOException {
        Optional<String> clientRedirectUri = OidcClientRedirect.take(request);
        if (clientRedirectUri.isEmpty()) {
            writeProblem(response, HttpStatus.UNAUTHORIZED, "OIDC sign-in was not started from a client");
            return;
        }
        if (!(authentication instanceof OAuth2AuthenticationToken oauthAuthentication)
                || !(oauthAuthentication.getPrincipal() instanceof OidcUser oidcUser)) {
            OidcClientRedirect.send(response, clientRedirectUri.get(), Map.of("error", "access_denied"));
            return;
        }
        String code;
        try {
            code = authService.issueOidcLoginCode(
                    oauthAuthentication.getAuthorizedClientRegistrationId(), oidcUser.getSubject());
        } catch (AuthException exception) {
            String error = exception.getStatus() == HttpStatus.FORBIDDEN ? "account_disabled" : "access_denied";
            OidcClientRedirect.send(response, clientRedirectUri.get(), Map.of("error", error));
            return;
        }
        OidcClientRedirect.send(response, clientRedirectUri.get(), Map.of("code", code));
    }

    private void writeProblem(HttpServletResponse response, HttpStatus status, String detail) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader("Cache-Control", "no-store");
        jsonMapper.writeValue(
                response.getWriter(),
                Map.of(
                        "type",
                        "about:blank",
                        "title",
                        status.getReasonPhrase(),
                        "status",
                        status.value(),
                        "detail",
                        detail));
    }
}
