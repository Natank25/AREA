package io.github.natank25.backend.api.connections;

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
        byte[] random = new byte[32];
        RANDOM.nextBytes(random);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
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

    @Transactional
    public Optional<ConsumedAuthorizationRequest> consume(String state) {
        if (state == null || state.isBlank()) {
            return Optional.empty();
        }
        return repository.findByStateHashForUpdate(hash(state)).map(record -> {
            repository.delete(record);
            return new ConsumedAuthorizationRequest(
                    record.getUserId(),
                    record.getServiceKey(),
                    new String(encryption.decrypt(record.getCodeVerifier()), StandardCharsets.US_ASCII),
                    record.getExpiresAt(),
                    record.getClientRedirectUri());
        });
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

    public record ConsumedAuthorizationRequest(
            UUID userId, String serviceKey, String codeVerifier, Instant expiresAt, String clientRedirectUri) {}
}
