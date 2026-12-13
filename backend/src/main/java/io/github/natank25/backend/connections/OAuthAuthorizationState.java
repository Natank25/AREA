package io.github.natank25.backend.connections;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(schema = "connections", name = "oauth_authorization_states")
public class OAuthAuthorizationState {

    @Id
    @Column(nullable = false, updatable = false)
    private String stateHash;

    @Column(nullable = false, updatable = false)
    private UUID userId;

    @Column(nullable = false, updatable = false)
    private String serviceKey;

    @Column(nullable = false, updatable = false)
    private byte[] codeVerifier;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false, updatable = false)
    private String clientRedirectUri;

    private String completionCodeHash;

    /** The provider's authorization code, encrypted, kept until the client exchanges the completion code. */
    private byte[] providerCode;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected OAuthAuthorizationState() {}

    public OAuthAuthorizationState(
            String stateHash,
            UUID userId,
            String serviceKey,
            byte[] codeVerifier,
            Instant expiresAt,
            String clientRedirectUri) {
        this.stateHash = stateHash;
        this.userId = userId;
        this.serviceKey = serviceKey;
        this.codeVerifier = codeVerifier;
        this.expiresAt = expiresAt;
        this.clientRedirectUri = clientRedirectUri;
    }

    public String getStateHash() {
        return stateHash;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getServiceKey() {
        return serviceKey;
    }

    public byte[] getCodeVerifier() {
        return codeVerifier;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public String getClientRedirectUri() {
        return clientRedirectUri;
    }

    public String getCompletionCodeHash() {
        return completionCodeHash;
    }

    public byte[] getProviderCode() {
        return providerCode;
    }

    /** Records the provider's callback; the authorization now waits for the client to exchange the completion code. */
    public void awaitCompletion(String completionCodeHash, byte[] providerCode, Instant expiresAt) {
        this.completionCodeHash = completionCodeHash;
        this.providerCode = providerCode;
        this.expiresAt = expiresAt;
    }
}
