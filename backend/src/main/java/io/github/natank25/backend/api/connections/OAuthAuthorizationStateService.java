package io.github.natank25.backend.api.connections;

import io.github.natank25.backend.connections.ConnectionTokenEncryption;
import io.github.natank25.backend.connections.OAuthAuthorizationState;
import io.github.natank25.backend.connections.OAuthAuthorizationStateRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("api")
public class OAuthAuthorizationStateService {

    private static final long STATE_LIFETIME_SECONDS = 600;
    /** How long the client has to exchange the completion code after the provider called back. */
    static final long COMPLETION_CODE_LIFETIME_SECONDS = 60;

    /** The user refused, or the provider reported an error. */
    public static final String ACCESS_DENIED = "access_denied";
    /** The authorization expired, belongs to another service, or the provider sent no code. */
    public static final String INVALID_REQUEST = "invalid_request";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OAuthAuthorizationStateRepository repository;
    private final ConnectionTokenEncryption encryption;

    public OAuthAuthorizationStateService(
            OAuthAuthorizationStateRepository repository, ConnectionTokenEncryption encryption) {
        this.repository = repository;
        this.encryption = encryption;
    }

    @Transactional
    public AuthorizationRequest create(UUID userId, String serviceKey, String clientRedirectUri) {
        repository.deleteAllByExpiresAtBefore(Instant.now());
        String state = randomToken();
        byte[] verifierBytes = new byte[32];
        RANDOM.nextBytes(verifierBytes);
        String verifier = Base64.getUrlEncoder().withoutPadding().encodeToString(verifierBytes);
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(sha256(verifier));
        repository.save(new OAuthAuthorizationState(
                hash(state),
                userId,
                serviceKey,
                encryption.encrypt(verifier.getBytes(StandardCharsets.US_ASCII)),
                Instant.now().plusSeconds(STATE_LIFETIME_SECONDS),
                clientRedirectUri));
        return new AuthorizationRequest(state, challenge);
    }

    /**
     * Records the provider's callback for {@code state}. The connection is not attached here: the browser
     * that reaches the callback has no AREA identity, so anyone could have opened the authorization URL.
     * The client that started the authorization gets a completion code instead, which it exchanges with its
     * Bearer token.
     *
     * @return empty when the state is unknown or its callback was already received
     */
    @Transactional
    public Optional<CallbackOutcome> receiveCallback(
            String state, String serviceKey, String providerCode, String providerError) {
        if (state == null || state.isBlank()) {
            return Optional.empty();
        }
        return repository
                .findByStateHashForUpdate(hash(state))
                .filter(record -> record.getCompletionCodeHash() == null)
                .map(record -> {
                    String failure = null;
                    if (!record.getExpiresAt().isAfter(Instant.now())
                            || !record.getServiceKey().equals(serviceKey)) {
                        failure = INVALID_REQUEST;
                    } else if (providerError != null) {
                        failure = ACCESS_DENIED;
                    } else if (providerCode == null || providerCode.isBlank()) {
                        failure = INVALID_REQUEST;
                    }
                    if (failure != null) {
                        repository.delete(record);
                        return CallbackOutcome.failed(record.getClientRedirectUri(), failure);
                    }
                    String completionCode = randomToken();
                    record.awaitCompletion(
                            hash(completionCode),
                            encryption.encrypt(providerCode.getBytes(StandardCharsets.UTF_8)),
                            Instant.now().plusSeconds(COMPLETION_CODE_LIFETIME_SECONDS));
                    return CallbackOutcome.completed(record.getClientRedirectUri(), completionCode);
                });
    }

    /**
     * Consumes a completion code: it works once, whoever presents it.
     *
     * @return empty when the code is unknown or already used
     */
    @Transactional
    public Optional<CompletedAuthorizationRequest> consumeCompletion(String completionCode) {
        if (completionCode == null || completionCode.isBlank()) {
            return Optional.empty();
        }
        return repository
                .findByCompletionCodeHashForUpdate(hash(completionCode))
                .map(record -> {
                    repository.delete(record);
                    return new CompletedAuthorizationRequest(
                            record.getUserId(),
                            record.getServiceKey(),
                            new String(encryption.decrypt(record.getCodeVerifier()), StandardCharsets.US_ASCII),
                            new String(encryption.decrypt(record.getProviderCode()), StandardCharsets.UTF_8),
                            record.getExpiresAt());
                });
    }

    private static String randomToken() {
        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    }

    private static String hash(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(sha256(value));
    }

    private static byte[] sha256(String value) {
        return sha256(value.getBytes(StandardCharsets.US_ASCII));
    }

    private static byte[] sha256(byte[] value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record AuthorizationRequest(String state, String codeChallenge) {}

    /**
     * Where to send the user after the provider's callback, with either a completion code or an {@code error}.
     */
    public record CallbackOutcome(String clientRedirectUri, String completionCode, String error) {

        static CallbackOutcome completed(String clientRedirectUri, String completionCode) {
            return new CallbackOutcome(clientRedirectUri, completionCode, null);
        }

        static CallbackOutcome failed(String clientRedirectUri, String error) {
            return new CallbackOutcome(clientRedirectUri, null, error);
        }
    }

    /** An authorization whose completion code was just consumed, with what the token exchange needs. */
    public record CompletedAuthorizationRequest(
            UUID userId, String serviceKey, String codeVerifier, String providerCode, Instant expiresAt) {}
}
