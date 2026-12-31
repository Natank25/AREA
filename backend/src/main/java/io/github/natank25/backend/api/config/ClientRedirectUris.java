package io.github.natank25.backend.api.config;

import io.github.natank25.backend.auth.AuthException;
import jakarta.validation.constraints.AssertTrue;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Client addresses that browser-based flows may send the user back to, such as the web app's page or the mobile app's
 * deep link ({@code area://oauth/done}). A client names one with a {@code redirectUri} parameter, which must match a
 * configured entry exactly; any other value would make the API an open redirect.
 */
@Component
@ConfigurationProperties(prefix = "area.clients")
@Validated
public class ClientRedirectUris {

    private List<String> redirectUris = new ArrayList<>();

    public List<String> getRedirectUris() {
        return redirectUris;
    }

    public void setRedirectUris(List<String> redirectUris) {
        this.redirectUris = redirectUris;
    }

    @AssertTrue(message = "Client redirect URIs must be absolute URIs without a fragment")
    public boolean isConfigurationValid() {
        return redirectUris.stream().allMatch(ClientRedirectUris::isAbsoluteWithoutFragment);
    }

    /**
     * Returns the requested redirect URI when it is allowed, or the first configured one when none is requested.
     *
     * @throws AuthException 400 when the URI is not allowed, or when none is requested and none is configured
     */
    public String resolve(String requested) {
        if (requested == null || requested.isBlank()) {
            if (redirectUris.isEmpty()) {
                throw new AuthException(
                        HttpStatus.BAD_REQUEST, "error.auth.noRedirectUri", "No client redirect URI is configured");
            }
            return redirectUris.getFirst();
        }
        if (!redirectUris.contains(requested)) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST, "error.auth.redirectUriNotAllowed", "Redirect URI is not allowed");
        }
        return requested;
    }

    /** Appends the parameters to the query of an allowed redirect URI, keeping any query it already has. */
    public static String withParameters(String redirectUri, Map<String, String> parameters) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(redirectUri);
        parameters.forEach(builder::queryParam);
        return builder.encode().build().toUriString();
    }

    private static boolean isAbsoluteWithoutFragment(String value) {
        try {
            URI uri = new URI(value);
            return uri.isAbsolute() && uri.getRawFragment() == null;
        } catch (URISyntaxException | NullPointerException exception) {
            return false;
        }
    }
}
