package io.github.natank25.backend.api.auth;

import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.AuthService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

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
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException, ServletException {
        if (!(authentication instanceof OAuth2AuthenticationToken oauthAuthentication)
                || !(oauthAuthentication.getPrincipal() instanceof OidcUser oidcUser)) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        AuthService.LoginResult result;
        try {
            result = authService.loginWithOidc(
                    oauthAuthentication.getAuthorizedClientRegistrationId(), oidcUser.getSubject());
        } catch (AuthException exception) {
            response.setStatus(exception.getStatus().value());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            jsonMapper.writeValue(
                    response.getWriter(),
                    java.util.Map.of(
                            "type",
                            "about:blank",
                            "title",
                            exception.getStatus().getReasonPhrase(),
                            "status",
                            exception.getStatus().value(),
                            "detail",
                            exception.getMessage()));
            return;
        }
        AuthController.LoginResponse loginResponse = new AuthController.LoginResponse(
                result.token(),
                "Bearer",
                result.expiresAt(),
                new AuthController.UserResponse(
                        result.user().getId(), result.user().getUsername()));
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");
        jsonMapper.writeValue(response.getWriter(), loginResponse);
    }
}
