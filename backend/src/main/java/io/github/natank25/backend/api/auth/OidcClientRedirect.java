package io.github.natank25.backend.api.auth;

import io.github.natank25.backend.api.config.ClientRedirectUris;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;

/** Sends the user back to the client that started an OIDC sign-in, as remembered by {@link OidcAuthController}. */
final class OidcClientRedirect {

    private OidcClientRedirect() {}

    /** Removes and returns the client redirect URI, so a sign-in can return to its client only once. */
    static Optional<String> take(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return Optional.empty();
        }
        Object value = session.getAttribute(OidcAuthController.CLIENT_REDIRECT_URI_SESSION_ATTRIBUTE);
        session.removeAttribute(OidcAuthController.CLIENT_REDIRECT_URI_SESSION_ATTRIBUTE);
        return value instanceof String uri ? Optional.of(uri) : Optional.empty();
    }

    static void send(HttpServletResponse response, String clientRedirectUri, Map<String, String> outcome)
            throws IOException {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Pragma", "no-cache");
        response.sendRedirect(ClientRedirectUris.withParameters(clientRedirectUri, outcome));
    }
}
