package io.github.natank25.backend.api.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@Profile("api")
public class OidcLoginFailureHandler implements AuthenticationFailureHandler {

    private final JsonMapper jsonMapper;

    public OidcLoginFailureHandler(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void onAuthenticationFailure(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull AuthenticationException exception)
            throws IOException {
        Optional<String> clientRedirectUri = OidcClientRedirect.take(request);
        if (clientRedirectUri.isPresent()) {
            OidcClientRedirect.send(response, clientRedirectUri.get(), Map.of("error", "access_denied"));
            return;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");
        jsonMapper.writeValue(
                response.getWriter(),
                Map.of(
                        "type", "about:blank",
                        "title", "Unauthorized",
                        "status", HttpServletResponse.SC_UNAUTHORIZED,
                        "detail", "OIDC sign-in failed"));
    }
}
