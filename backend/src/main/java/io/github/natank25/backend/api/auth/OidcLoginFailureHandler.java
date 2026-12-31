package io.github.natank25.backend.api.auth;

import io.github.natank25.backend.common.LocalizedMessage;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.LocaleResolver;
import tools.jackson.databind.json.JsonMapper;

@Component
@Profile("api")
public class OidcLoginFailureHandler implements AuthenticationFailureHandler {

    private final JsonMapper jsonMapper;
    private final MessageSource messages;
    private final LocaleResolver localeResolver;

    public OidcLoginFailureHandler(JsonMapper jsonMapper, MessageSource messages, LocaleResolver localeResolver) {
        this.jsonMapper = jsonMapper;
        this.messages = messages;
        this.localeResolver = localeResolver;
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
        Locale locale = localeResolver.resolveLocale(request);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");
        jsonMapper.writeValue(
                response.getWriter(),
                Map.of(
                        "type",
                        "about:blank",
                        "title",
                        LocalizedMessage.of("error.title.status.401", "Unauthorized")
                                .resolve(messages, locale),
                        "status",
                        HttpServletResponse.SC_UNAUTHORIZED,
                        "detail",
                        LocalizedMessage.of("error.auth.oidcFailed", "OIDC sign-in failed")
                                .resolve(messages, locale)));
    }
}
