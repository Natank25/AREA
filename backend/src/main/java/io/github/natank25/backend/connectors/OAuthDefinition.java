package io.github.natank25.backend.connectors;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * How a service grants access to a user's account with the OAuth 2.0 authorization code flow. These facts are the
 * same for every deployment, so the connector declares them; the client credentials come from the configuration.
 *
 * @param authorizationUri HTTPS address where the user grants access
 * @param tokenUri HTTPS address that exchanges the authorization code
 * @param scopes permissions the capabilities of the service need, at least one
 * @param authorizationParameters provider-specific parameters added to the authorization request
 */
public record OAuthDefinition(
        String authorizationUri, String tokenUri, List<String> scopes, Map<String, String> authorizationParameters) {

    /** Parameters of the authorization request that the API sets itself. */
    private static final Set<String> RESERVED_PARAMETERS = Set.of(
            "response_type", "client_id", "redirect_uri", "scope", "state", "code_challenge", "code_challenge_method");

    public OAuthDefinition {
        requireHttps("authorization URI", authorizationUri);
        requireHttps("token URI", tokenUri);
        scopes = List.copyOf(scopes);
        authorizationParameters = Map.copyOf(authorizationParameters);
        if (scopes.isEmpty() || scopes.stream().anyMatch(String::isBlank)) {
            throw new IllegalArgumentException("An OAuth definition needs at least one scope, and no blank one");
        }
        authorizationParameters.forEach((name, value) -> {
            if (name.isBlank() || value.isBlank()) {
                throw new IllegalArgumentException("OAuth authorization parameters must not be blank");
            }
            if (RESERVED_PARAMETERS.contains(name)) {
                throw new IllegalArgumentException("The OAuth authorization parameter " + name + " is reserved");
            }
        });
    }

    private static void requireHttps(String name, String value) {
        URI uri = URI.create(value);
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
            throw new IllegalArgumentException("The OAuth " + name + " must be an HTTPS address: " + value);
        }
    }
}
