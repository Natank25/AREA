package io.github.natank25.backend.api.connections;

import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * The secrets of service connections. Endpoints and scopes are not configured here: each connector declares them in
 * its {@link io.github.natank25.backend.connectors.OAuthDefinition}.
 */
@Component
@ConfigurationProperties(prefix = "area.connections")
public class ConnectionOAuthProperties {

    private static final int ENCRYPTION_KEY_LENGTH = 32;

    private String encryptionKey;

    /** Client credentials by service key. */
    private Map<String, Client> oauth = new LinkedHashMap<>();

    public String getEncryptionKey() {
        return encryptionKey;
    }

    public void setEncryptionKey(String encryptionKey) {
        this.encryptionKey = encryptionKey;
    }

    public Map<String, Client> getOauth() {
        return oauth;
    }

    public void setOauth(Map<String, Client> oauth) {
        this.oauth = oauth;
    }

    /** @throws IllegalStateException when the key is missing or is not a Base64-encoded 256-bit key */
    public byte[] encryptionKeyBytes() {
        if (encryptionKey == null || encryptionKey.isBlank()) {
            throw new IllegalStateException("area.connections.encryption-key is required by service connections");
        }
        byte[] key;
        try {
            key = Base64.getDecoder().decode(encryptionKey);
        } catch (IllegalArgumentException exception) {
            // The cause is left out: its message may quote the key.
            throw new IllegalStateException("area.connections.encryption-key is not valid Base64");
        }
        if (key.length != ENCRYPTION_KEY_LENGTH) {
            throw new IllegalStateException(
                    "area.connections.encryption-key must be " + ENCRYPTION_KEY_LENGTH + " bytes long once decoded");
        }
        return key;
    }

    /** The credentials of the OAuth application registered with a provider. */
    public static class Client {

        private String clientId;

        private String clientSecret;

        public String getClientId() {
            return clientId;
        }

        public void setClientId(String clientId) {
            this.clientId = clientId;
        }

        public String getClientSecret() {
            return clientSecret;
        }

        public void setClientSecret(String clientSecret) {
            this.clientSecret = clientSecret;
        }
    }
}
