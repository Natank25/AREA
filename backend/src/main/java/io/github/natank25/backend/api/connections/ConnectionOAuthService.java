package io.github.natank25.backend.api.connections;

import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.auth.UserRepository;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import io.github.natank25.backend.connections.ConnectionOAuthClients;
import io.github.natank25.backend.connections.ConnectionStatus;
import io.github.natank25.backend.connections.ConnectionTokenClient;
import io.github.natank25.backend.connections.ConnectionTokenEncryption;
import io.github.natank25.backend.connections.ServiceConnection;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
import io.github.natank25.backend.connections.TokenRequestException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2Token;
import org.springframework.security.oauth2.core.endpoint.OAuth2AccessTokenResponse;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationExchange;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationResponse;
import org.springframework.security.oauth2.core.endpoint.PkceParameterNames;
import org.springframework.stereotype.Service;

@Service
@Profile("api")
public class ConnectionOAuthService {

    private final ConnectionOAuthClients clients;
    private final OAuthAuthorizationStateService stateService;
    private final ConnectionTokenEncryption encryption;
    private final CatalogServiceRepository catalogServices;
    private final ServiceConnectionRepository connections;
    private final UserRepository users;
    private final ConnectionTokenClient tokenClient;

    ConnectionOAuthService(
            ConnectionOAuthClients clients,
            OAuthAuthorizationStateService stateService,
            ConnectionTokenEncryption encryption,
            CatalogServiceRepository catalogServices,
            ServiceConnectionRepository connections,
            UserRepository users,
            ConnectionTokenClient tokenClient) {
        this.clients = clients;
        this.stateService = stateService;
        this.encryption = encryption;
        this.catalogServices = catalogServices;
        this.connections = connections;
        this.users = users;
        this.tokenClient = tokenClient;
    }

    /** Starts an authorization whose callback will send the user back to {@code clientRedirectUri}. */
    public ConnectionAuthorization start(UUID userId, String serviceKey, String clientRedirectUri) {
        requireAvailableService(serviceKey);
        ConnectionOAuthClients.Client client = requireClient(serviceKey);
        OAuthAuthorizationStateService.AuthorizationRequest request =
                stateService.create(userId, serviceKey, clientRedirectUri);
        Map<String, Object> parameters = new LinkedHashMap<>(client.authorizationParameters());
        parameters.put(PkceParameterNames.CODE_CHALLENGE, request.codeChallenge());
        parameters.put(PkceParameterNames.CODE_CHALLENGE_METHOD, "S256");
        String authorizationUri = authorizationRequest(client.registration())
                .state(request.state())
                .additionalParameters(parameters)
                .build()
                .getAuthorizationRequestUri();
        return new ConnectionAuthorization(authorizationUri);
    }

    /**
     * Records the provider's callback without attaching anything to an account.
     *
     * @return where to send the user, with a completion code or an error; empty when the state is unknown or was
     *     already used, since there is then no trusted client to send the user back to
     */
    public Optional<OAuthAuthorizationStateService.CallbackOutcome> callback(
            String serviceKey, String code, String state, String providerError) {
        return stateService.receiveCallback(state, serviceKey, code, providerError);
    }

    /**
     * Attaches the service to {@code userId}'s account, using the completion code the callback sent to the client.
     * The code is consumed first, so a code presented by another account cannot be retried.
     *
     * @throws AuthException 400 when the code is unknown, used, expired or for another service; 403 when the
     *     authorization was started by another account, before any call to the provider
     */
    public ServiceConnection exchange(UUID userId, String serviceKey, String completionCode) {
        OAuthAuthorizationStateService.CompletedAuthorizationRequest authorization = stateService
                .consumeCompletion(completionCode)
                .filter(candidate -> candidate.expiresAt().isAfter(Instant.now())
                        && candidate.serviceKey().equals(serviceKey))
                .orElseThrow(() -> new AuthException(
                        HttpStatus.BAD_REQUEST, "error.connection.invalidCode", "Invalid or expired connection code"));
        if (!authorization.userId().equals(userId)) {
            throw new AuthException(
                    HttpStatus.FORBIDDEN,
                    "error.connection.otherAccount",
                    "This authorization was started by another account");
        }
        return connect(userId, serviceKey, authorization.providerCode(), authorization.codeVerifier());
    }

    private ServiceConnection connect(UUID userId, String serviceKey, String code, String codeVerifier) {
        requireAvailableService(serviceKey);
        ClientRegistration registration = requireClient(serviceKey).registration();
        User user = users.findById(userId)
                .orElseThrow(() -> new AuthException(
                        HttpStatus.UNAUTHORIZED, "error.auth.accountNotFound", "Account no longer exists"));
        if (user.getDisabledAt() != null) {
            throw new AuthException(HttpStatus.FORBIDDEN, "error.auth.accountDisabled", "This account is disabled");
        }

        OAuth2AccessTokenResponse tokenResponse = exchangeCode(grantRequest(registration, code, codeVerifier));
        OAuth2AccessToken accessToken = tokenResponse.getAccessToken();

        ServiceConnection connection = connections
                .findByUserIdAndServiceKey(user.getId(), serviceKey)
                .orElseGet(() -> new ServiceConnection(user.getId(), serviceKey));
        connection.setAccessToken(encrypt(accessToken));
        if (tokenResponse.getRefreshToken() != null) {
            connection.setRefreshToken(encrypt(tokenResponse.getRefreshToken()));
        }
        // A provider that grants exactly the requested scopes may leave them out of its response.
        connection.setScopes(
                List.copyOf(accessToken.getScopes().isEmpty() ? registration.getScopes() : accessToken.getScopes()));
        connection.setExpiresAt(ConnectionTokenClient.expiresAt(tokenResponse));
        connection.setStatus(ConnectionStatus.ACTIVE);
        return connections.save(connection);
    }

    private OAuth2AccessTokenResponse exchangeCode(OAuth2AuthorizationCodeGrantRequest request) {
        try {
            return tokenClient.exchange(request);
        } catch (TokenRequestException exception) {
            throw new AuthException(
                    HttpStatus.BAD_GATEWAY,
                    "error.connection.tokenExchangeFailed",
                    "Service token exchange failed: {0}",
                    exception.localizedMessage());
        }
    }

    private static OAuth2AuthorizationCodeGrantRequest grantRequest(
            ClientRegistration registration, String code, String codeVerifier) {
        OAuth2AuthorizationRequest request = authorizationRequest(registration)
                .attributes(Map.of(PkceParameterNames.CODE_VERIFIER, codeVerifier))
                .build();
        OAuth2AuthorizationResponse response = OAuth2AuthorizationResponse.success(code)
                .redirectUri(registration.getRedirectUri())
                .build();
        return new OAuth2AuthorizationCodeGrantRequest(
                registration, new OAuth2AuthorizationExchange(request, response));
    }

    private static OAuth2AuthorizationRequest.Builder authorizationRequest(ClientRegistration registration) {
        return OAuth2AuthorizationRequest.authorizationCode()
                .authorizationUri(registration.getProviderDetails().getAuthorizationUri())
                .clientId(registration.getClientId())
                .redirectUri(registration.getRedirectUri())
                .scopes(registration.getScopes());
    }

    private byte[] encrypt(OAuth2Token token) {
        return encryption.encrypt(token.getTokenValue().getBytes(StandardCharsets.UTF_8));
    }

    private void requireAvailableService(String serviceKey) {
        catalogServices
                .findById(serviceKey)
                .filter(candidate -> candidate.getDisabledAt() == null)
                .orElseThrow(() -> new AuthException(
                        HttpStatus.NOT_FOUND, "error.connection.serviceUnavailable", "OAuth service is not available"));
    }

    private ConnectionOAuthClients.Client requireClient(String serviceKey) {
        return clients.find(serviceKey)
                .orElseThrow(() -> new AuthException(
                        HttpStatus.NOT_FOUND,
                        "error.connection.oauthNotConfigured",
                        "OAuth authorization is not configured for this service"));
    }

    public record ConnectionAuthorization(String location) {}
}
