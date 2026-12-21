package io.github.natank25.backend.connections;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.core.endpoint.OAuth2AccessTokenResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Gives runners the access tokens of the services their workflow's owner connected. Ask for a token at each step
 * instead of keeping it, and never put it in an output, a log or an error message.
 */
@Service
public class ConnectionTokens {

    /** A token with less time left than this is refreshed, so it does not expire while the runner uses it. */
    private static final Duration MINIMUM_LIFETIME = Duration.ofSeconds(60);

    private final ServiceConnectionRepository connections;
    private final ConnectionOAuthClients clients;
    private final ConnectionTokenClient tokenClient;
    private final ConnectionTokenEncryption encryption;
    private final TransactionTemplate transactions;

    ConnectionTokens(
            ServiceConnectionRepository connections,
            ConnectionOAuthClients clients,
            ConnectionTokenClient tokenClient,
            ConnectionTokenEncryption encryption,
            PlatformTransactionManager transactionManager) {
        this.connections = connections;
        this.clients = clients;
        this.tokenClient = tokenClient;
        this.encryption = encryption;
        this.transactions = new TransactionTemplate(transactionManager);
        // A refresh must be kept even if the caller's own transaction fails: the provider may have already
        // replaced the old refresh token.
        this.transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * A valid access token of {@code ownerId} for {@code serviceKey}, refreshed first when it is about to expire.
     *
     * @throws ConnectionUnavailableException permanent when the service is not connected or must be connected again;
     *     retryable when the provider is temporarily unavailable
     */
    public String accessToken(UUID ownerId, String serviceKey) throws ConnectionUnavailableException {
        ServiceConnection connection = requireActive(
                connections.findByUserIdAndServiceKey(ownerId, serviceKey).orElse(null), serviceKey);
        if (!needsRefresh(connection)) {
            return decrypt(connection.getAccessToken());
        }
        // The failure is returned, not thrown, so that the transaction still saves the new status.
        Result result = transactions.execute(status -> refreshLocked(ownerId, serviceKey));
        if (result.failure() != null) {
            throw result.failure();
        }
        return result.accessToken();
    }

    /** Reads the connection again under its row lock: another worker may have refreshed it in the meantime. */
    private Result refreshLocked(UUID ownerId, String serviceKey) {
        try {
            ServiceConnection connection = requireActive(
                    connections
                            .findByUserIdAndServiceKeyForUpdate(ownerId, serviceKey)
                            .orElse(null),
                    serviceKey);
            if (needsRefresh(connection)) {
                refresh(connection);
            }
            return new Result(decrypt(connection.getAccessToken()), null);
        } catch (ConnectionUnavailableException exception) {
            return new Result(null, exception);
        }
    }

    private void refresh(ServiceConnection connection) throws ConnectionUnavailableException {
        String serviceKey = connection.getServiceKey();
        if (connection.getRefreshToken() == null) {
            connection.setStatus(ConnectionStatus.EXPIRED);
            throw reconnect(serviceKey);
        }
        ConnectionOAuthClients.Client client = clients.find(serviceKey)
                .orElseThrow(() -> new ConnectionUnavailableException(
                        "The OAuth client of " + serviceKey + " is not configured", false));
        OAuth2AccessTokenResponse response;
        try {
            response = tokenClient.refresh(
                    client.registration(),
                    decrypt(connection.getAccessToken()),
                    decrypt(connection.getRefreshToken()),
                    new LinkedHashSet<>(connection.getScopes()));
        } catch (TokenRequestException exception) {
            if (exception.getReason() == TokenRequestException.Reason.INVALID_GRANT) {
                connection.setStatus(ConnectionStatus.EXPIRED);
                throw reconnect(serviceKey);
            }
            throw new ConnectionUnavailableException(
                    "Could not refresh the " + serviceKey + " connection: " + exception.getMessage(),
                    exception.getReason() == TokenRequestException.Reason.UNAVAILABLE);
        }
        // The response carries the previous refresh token and scopes when the provider sent none.
        connection.setAccessToken(encrypt(response.getAccessToken().getTokenValue()));
        connection.setRefreshToken(encrypt(response.getRefreshToken().getTokenValue()));
        connection.setScopes(List.copyOf(response.getAccessToken().getScopes()));
        connection.setExpiresAt(ConnectionTokenClient.expiresAt(response));
    }

    private static ServiceConnection requireActive(ServiceConnection connection, String serviceKey)
            throws ConnectionUnavailableException {
        if (connection == null || connection.getAccessToken() == null) {
            throw new ConnectionUnavailableException("The service " + serviceKey + " is not connected", false);
        }
        if (connection.getStatus() != ConnectionStatus.ACTIVE) {
            throw reconnect(serviceKey);
        }
        return connection;
    }

    private static ConnectionUnavailableException reconnect(String serviceKey) {
        return new ConnectionUnavailableException(
                "The " + serviceKey + " connection is no longer valid: connect the service again", false);
    }

    /** A token without an expiration time never needs a refresh. */
    private static boolean needsRefresh(ServiceConnection connection) {
        return connection.getExpiresAt() != null
                && connection.getExpiresAt().isBefore(Instant.now().plus(MINIMUM_LIFETIME));
    }

    private byte[] encrypt(String token) {
        return encryption.encrypt(token.getBytes(StandardCharsets.UTF_8));
    }

    private String decrypt(byte[] token) {
        return new String(encryption.decrypt(token), StandardCharsets.UTF_8);
    }

    private record Result(String accessToken, ConnectionUnavailableException failure) {}
}
