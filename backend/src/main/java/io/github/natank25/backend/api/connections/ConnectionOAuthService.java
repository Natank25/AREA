package io.github.natank25.backend.api.connections;

import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.auth.UserRepository;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import io.github.natank25.backend.connections.ConnectionStatus;
import io.github.natank25.backend.connections.ServiceConnection;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
@Profile("api")
public class ConnectionOAuthService {

    private final ConnectionOAuthProperties properties;
    private final OAuthAuthorizationStateService stateService;
    private final ConnectionTokenEncryption encryption;
    private final CatalogServiceRepository catalogServices;
    private final ServiceConnectionRepository connections;
    private final UserRepository users;
    private final RestClient restClient;

    public ConnectionOAuthService(
            ConnectionOAuthProperties properties,
            OAuthAuthorizationStateService stateService,
            ConnectionTokenEncryption encryption,
            CatalogServiceRepository catalogServices,
            ServiceConnectionRepository connections,
            UserRepository users,
            RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.stateService = stateService;
        this.encryption = encryption;
        this.catalogServices = catalogServices;
        this.connections = connections;
        this.users = users;
        this.restClient = restClientBuilder.build();
    }

    /** Starts an authorization whose callback will send the user back to {@code clientRedirectUri}. */
    public ConnectionAuthorization start(UUID userId, String serviceKey, String clientRedirectUri) {
        requireAvailableService(serviceKey);
        ConnectionOAuthProperties.Provider provider = requireProvider(serviceKey);
        OAuthAuthorizationStateService.AuthorizationRequest request =
                stateService.create(userId, serviceKey, clientRedirectUri);
        String scope = String.join(" ", provider.getScopes());
        org.springframework.web.util.UriComponentsBuilder authorizationUriBuilder =
                org.springframework.web.util.UriComponentsBuilder.fromUriString(provider.getAuthorizationUri())
                        .queryParam("response_type", "code")
                        .queryParam("client_id", provider.getClientId())
                        .queryParam("redirect_uri", provider.getRedirectUri())
                        .queryParam("scope", scope)
                        .queryParam("state", request.state())
                        .queryParam("code_challenge", request.codeChallenge())
                        .queryParam("code_challenge_method", "S256");
        provider.getAuthorizationParameters().forEach(authorizationUriBuilder::queryParam);
        String authorizationUri = authorizationUriBuilder.build().encode().toUriString();
        return new ConnectionAuthorization(authorizationUri);
    }

    /**
     * Completes an authorization from the provider's callback.
     *
     * @throws AuthException 400 when the state is unknown, since there is then no trusted client to send the user
     *     back to
     * @throws ConnectionAuthorizationFailure for any later failure, carrying the client to send the user back to
     */
    public CompletedAuthorization complete(String serviceKey, String code, String state, String providerError) {
        OAuthAuthorizationStateService.ConsumedAuthorizationRequest authorization = stateService
                .consume(state)
                .orElseThrow(() -> new AuthException(HttpStatus.BAD_REQUEST, "Invalid or expired OAuth state"));
        String clientRedirectUri = authorization.clientRedirectUri();
        if (!authorization.expiresAt().isAfter(Instant.now())
                || !authorization.serviceKey().equals(serviceKey)) {
            throw new ConnectionAuthorizationFailure(clientRedirectUri, ConnectionAuthorizationFailure.INVALID_REQUEST);
        }
        if (providerError != null) {
            throw new ConnectionAuthorizationFailure(clientRedirectUri, ConnectionAuthorizationFailure.ACCESS_DENIED);
        }
        if (code == null || code.isBlank()) {
            throw new ConnectionAuthorizationFailure(clientRedirectUri, ConnectionAuthorizationFailure.INVALID_REQUEST);
        }
        try {
            ServiceConnection connection =
                    connect(authorization.userId(), serviceKey, code, authorization.codeVerifier());
            return new CompletedAuthorization(connection, clientRedirectUri);
        } catch (AuthException exception) {
            throw new ConnectionAuthorizationFailure(clientRedirectUri, failureCode(exception));
        }
    }

    private static String failureCode(AuthException exception) {
        return switch (exception.getStatus()) {
            case UNAUTHORIZED, FORBIDDEN -> ConnectionAuthorizationFailure.ACCOUNT_UNAVAILABLE;
            case NOT_FOUND -> ConnectionAuthorizationFailure.SERVICE_UNAVAILABLE;
            default -> ConnectionAuthorizationFailure.PROVIDER_ERROR;
        };
    }

    private ServiceConnection connect(UUID userId, String serviceKey, String code, String codeVerifier) {
        requireAvailableService(serviceKey);
        ConnectionOAuthProperties.Provider provider = requireProvider(serviceKey);
        User user = users.findById(userId)
                .orElseThrow(() -> new AuthException(HttpStatus.UNAUTHORIZED, "Account no longer exists"));
        if (user.getDisabledAt() != null) {
            throw new AuthException(HttpStatus.FORBIDDEN, "This account is disabled");
        }

        Map<String, Object> tokenResponse = exchangeCode(provider, code, codeVerifier);
        String accessToken = requiredString(tokenResponse, "access_token");
        String tokenType = requiredString(tokenResponse, "token_type");
        if (!"bearer".equalsIgnoreCase(tokenType)) {
            throw new AuthException(HttpStatus.BAD_GATEWAY, "Provider returned an unsupported token type");
        }

        ServiceConnection connection = connections
                .findByUserIdAndServiceKey(user.getId(), serviceKey)
                .orElseGet(() -> new ServiceConnection(user.getId(), serviceKey));
        connection.setAccessToken(encryption.encrypt(accessToken.getBytes(StandardCharsets.UTF_8)));
        String refreshToken = optionalString(tokenResponse, "refresh_token");
        if (refreshToken != null) {
            connection.setRefreshToken(encryption.encrypt(refreshToken.getBytes(StandardCharsets.UTF_8)));
        }
        connection.setScopes(scopes(tokenResponse, provider.getScopes()));
        connection.setExpiresAt(expiresAt(tokenResponse));
        connection.setStatus(ConnectionStatus.ACTIVE);
        return connections.save(connection);
    }

    private Map<String, Object> exchangeCode(
            ConnectionOAuthProperties.Provider provider, String code, String codeVerifier) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", provider.getRedirectUri());
        form.add("client_id", provider.getClientId());
        form.add("client_secret", provider.getClientSecret());
        form.add("code_verifier", codeVerifier);
        try {
            Map<String, Object> response = restClient
                    .post()
                    .uri(provider.getTokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(form)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (response == null) {
                throw new AuthException(HttpStatus.BAD_GATEWAY, "Provider returned an invalid token response");
            }
            return response;
        } catch (RestClientException exception) {
            throw new AuthException(HttpStatus.BAD_GATEWAY, "Service token exchange failed");
        }
    }

    private void requireAvailableService(String serviceKey) {
        catalogServices
                .findById(serviceKey)
                .filter(candidate -> candidate.getDisabledAt() == null && candidate.isRequiresOauth())
                .orElseThrow(() -> new AuthException(HttpStatus.NOT_FOUND, "OAuth service is not available"));
    }

    private ConnectionOAuthProperties.Provider requireProvider(String serviceKey) {
        ConnectionOAuthProperties.Provider provider = properties.getOauth().get(serviceKey);
        if (provider == null || !provider.isConfigured()) {
            throw new AuthException(HttpStatus.NOT_FOUND, "OAuth authorization is not configured for this service");
        }
        return provider;
    }

    private static String requiredString(Map<String, Object> response, String key) {
        String value = optionalString(response, key);
        if (value == null) {
            throw new AuthException(HttpStatus.BAD_GATEWAY, "Provider returned an invalid token response");
        }
        return value;
    }

    private static String optionalString(Map<String, Object> response, String key) {
        Object value = response.get(key);
        return value instanceof String text && !text.isBlank() ? text : null;
    }

    private static List<String> scopes(Map<String, Object> response, List<String> configuredScopes) {
        String returnedScopes = optionalString(response, "scope");
        if (returnedScopes == null) {
            return List.copyOf(configuredScopes);
        }
        List<String> scopes = new ArrayList<>();
        for (String scope : returnedScopes.split("\\s+")) {
            if (!scope.isBlank()) {
                scopes.add(scope);
            }
        }
        return List.copyOf(scopes);
    }

    private static Instant expiresAt(Map<String, Object> response) {
        Object expiresIn = response.get("expires_in");
        if (expiresIn == null) {
            return null;
        }
        try {
            long seconds =
                    expiresIn instanceof Number number ? number.longValue() : Long.parseLong(expiresIn.toString());
            if (seconds <= 0) {
                throw new NumberFormatException();
            }
            return Instant.now().plusSeconds(seconds);
        } catch (NumberFormatException exception) {
            throw new AuthException(HttpStatus.BAD_GATEWAY, "Provider returned an invalid token expiration");
        }
    }

    public record ConnectionAuthorization(String location) {}

    /** A saved connection and the client that started its authorization. */
    public record CompletedAuthorization(ServiceConnection connection, String clientRedirectUri) {}
}
