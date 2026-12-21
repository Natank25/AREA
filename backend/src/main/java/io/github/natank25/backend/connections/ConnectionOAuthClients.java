package io.github.natank25.backend.connections;

import io.github.natank25.backend.common.AreaProperties;
import io.github.natank25.backend.connectors.ConnectorService;
import io.github.natank25.backend.connectors.OAuthDefinition;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.stereotype.Component;

/**
 * The OAuth clients of the services users can connect: what each connector declares in its {@link OAuthDefinition},
 * completed with the configured credentials. A service without credentials has no client. The application does not
 * start when the configuration is incomplete or names a service that does not use OAuth.
 *
 * <p>This is deliberately not a {@code ClientRegistrationRepository} bean: Spring Security would offer these clients
 * for signing in to AREA.
 */
@Component
public class ConnectionOAuthClients {

    /** Route of the API that receives a provider's callback. Provider consoles must register this exact path. */
    private static final String CALLBACK_PATH = "/api/v1/connections/{service}/callback";

    private static final String PREFIX = "area.connections.oauth.";

    /** The only host allowed without HTTPS: the callback then never leaves the user's machine. */
    private static final String LOOPBACK_ADDRESS = "127.0.0.1";

    private final Map<String, Client> clients;

    public ConnectionOAuthClients(
            List<ConnectorService> services, ConnectionOAuthProperties properties, AreaProperties areaProperties) {
        Map<String, OAuthDefinition> definitions = new LinkedHashMap<>();
        services.forEach(
                service -> service.oauth().ifPresent(definition -> definitions.put(service.key(), definition)));

        Map<String, Client> configured = new LinkedHashMap<>();
        properties.getOauth().forEach((serviceKey, credentials) -> {
            OAuthDefinition definition = definitions.get(serviceKey);
            if (definition == null) {
                throw new IllegalStateException(PREFIX + serviceKey + " does not match a service that uses OAuth");
            }
            boolean hasId = hasText(credentials.getClientId());
            boolean hasSecret = hasText(credentials.getClientSecret());
            if (hasId != hasSecret) {
                throw new IllegalStateException(
                        PREFIX + serviceKey + (hasId ? ".client-secret" : ".client-id") + " is missing");
            }
            if (hasId) {
                String redirectUri = publicUrl(areaProperties) + CALLBACK_PATH.replace("{service}", serviceKey);
                configured.put(
                        serviceKey,
                        new Client(
                                registration(serviceKey, definition, credentials, redirectUri),
                                definition.authorizationParameters()));
            }
        });
        if (!configured.isEmpty()) {
            properties.encryptionKeyBytes();
        }
        this.clients = Map.copyOf(configured);
    }

    /** The client of {@code serviceKey}, or empty when its credentials are not configured. */
    public Optional<Client> find(String serviceKey) {
        return Optional.ofNullable(clients.get(serviceKey));
    }

    private static ClientRegistration registration(
            String serviceKey,
            OAuthDefinition definition,
            ConnectionOAuthProperties.Client credentials,
            String redirectUri) {
        return ClientRegistration.withRegistrationId(serviceKey)
                .clientId(credentials.getClientId())
                .clientSecret(credentials.getClientSecret())
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationUri(definition.authorizationUri())
                .tokenUri(definition.tokenUri())
                .redirectUri(redirectUri)
                .scope(definition.scopes())
                .build();
    }

    /** The public address of the API, without a trailing slash. */
    private static String publicUrl(AreaProperties properties) {
        String value = properties.getPublicUrl();
        if (!hasText(value)) {
            throw new IllegalStateException("area.public-url is required by service connections");
        }
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("area.public-url is not a valid address: " + value, exception);
        }
        boolean local = "http".equalsIgnoreCase(uri.getScheme()) && LOOPBACK_ADDRESS.equals(uri.getHost());
        if (!("https".equalsIgnoreCase(uri.getScheme()) || local)
                || uri.getHost() == null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            throw new IllegalStateException("area.public-url must be an HTTPS address, or http://" + LOOPBACK_ADDRESS
                    + " for local development, without a query or fragment: " + value);
        }
        return value.replaceAll("/+$", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /** A configured client, with the provider-specific parameters of its authorization requests. */
    public record Client(ClientRegistration registration, Map<String, String> authorizationParameters) {}
}
