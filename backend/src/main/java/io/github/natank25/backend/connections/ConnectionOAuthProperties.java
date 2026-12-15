package io.github.natank25.backend.connections;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import java.net.URI;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@ConfigurationProperties(prefix = "area.connections")
@Validated
public class ConnectionOAuthProperties {

    private String encryptionKey;

    @Valid
    private Map<String, Provider> oauth = new LinkedHashMap<>();

    public String getEncryptionKey() {
        return encryptionKey;
    }

    public void setEncryptionKey(String encryptionKey) {
        this.encryptionKey = encryptionKey;
    }

    public Map<String, Provider> getOauth() {
        return oauth;
    }

    public void setOauth(Map<String, Provider> oauth) {
        this.oauth = oauth;
    }

    public byte[] encryptionKeyBytes() {
        if (encryptionKey == null || encryptionKey.isBlank()) {
            throw new IllegalStateException("Service connection encryption key is not configured");
        }
        return Base64.getDecoder().decode(encryptionKey);
    }

    @AssertTrue(message = "Service OAuth providers require valid HTTPS endpoints and a 256-bit Base64 encryption key")
    public boolean isConfigurationValid() {
        boolean hasConfiguredProvider = oauth.values().stream().anyMatch(Provider::hasCredentials);
        if (!hasConfiguredProvider) {
            return true;
        }
        if (encryptionKey == null || encryptionKey.isBlank()) {
            return false;
        }
        try {
            if (Base64.getDecoder().decode(encryptionKey).length != 32) {
                return false;
            }
        } catch (IllegalArgumentException exception) {
            return false;
        }
        return oauth.entrySet().stream()
                .allMatch(entry -> !entry.getValue().hasCredentials()
                        || (entry.getKey().matches("[a-z][a-z0-9_-]{0,63}")
                                && entry.getValue().isConfigured()
                                && entry.getValue().hasValidEndpoints()));
    }

    public static class Provider {

        private String authorizationUri;

        private String tokenUri;

        private String redirectUri;

        private String clientId;

        private String clientSecret;

        private List<String> scopes = new ArrayList<>();

        private Map<String, String> authorizationParameters = new LinkedHashMap<>();

        public String getAuthorizationUri() {
            return authorizationUri;
        }

        public void setAuthorizationUri(String authorizationUri) {
            this.authorizationUri = authorizationUri;
        }

        public String getTokenUri() {
            return tokenUri;
        }

        public void setTokenUri(String tokenUri) {
            this.tokenUri = tokenUri;
        }

        public String getRedirectUri() {
            return redirectUri;
        }

        public void setRedirectUri(String redirectUri) {
            this.redirectUri = redirectUri;
        }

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

        public List<String> getScopes() {
            return scopes;
        }

        public void setScopes(List<String> scopes) {
            this.scopes = scopes;
        }

        public Map<String, String> getAuthorizationParameters() {
            return authorizationParameters;
        }

        public void setAuthorizationParameters(Map<String, String> authorizationParameters) {
            this.authorizationParameters = authorizationParameters;
        }

        public boolean isConfigured() {
            return hasText(authorizationUri)
                    && hasText(tokenUri)
                    && hasText(redirectUri)
                    && hasText(clientId)
                    && hasText(clientSecret);
        }

        boolean hasCredentials() {
            return hasText(clientId) || hasText(clientSecret);
        }

        boolean hasValidEndpoints() {
            return isHttps(authorizationUri)
                    && isHttps(tokenUri)
                    && isHttpsOrLoopbackHttp(redirectUri)
                    && !scopes.isEmpty()
                    && scopes.stream().allMatch(Provider::hasText)
                    && authorizationParameters.entrySet().stream()
                            .allMatch(entry -> hasText(entry.getKey())
                                    && hasText(entry.getValue())
                                    && !isReservedAuthorizationParameter(entry.getKey()));
        }

        private static boolean isReservedAuthorizationParameter(String key) {
            return List.of(
                            "response_type",
                            "client_id",
                            "redirect_uri",
                            "scope",
                            "state",
                            "code_challenge",
                            "code_challenge_method")
                    .contains(key);
        }

        private static boolean isHttps(String value) {
            try {
                URI uri = URI.create(value);
                return uri.isAbsolute() && "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null;
            } catch (IllegalArgumentException exception) {
                return false;
            }
        }

        /**
         * The callback may use plain HTTP on a loopback host, which providers such as Google accept for
         * local development; any other callback must use HTTPS.
         */
        private static boolean isHttpsOrLoopbackHttp(String value) {
            if (isHttps(value)) {
                return true;
            }
            try {
                URI uri = URI.create(value);
                return uri.isAbsolute()
                        && "http".equalsIgnoreCase(uri.getScheme())
                        && List.of("localhost", "127.0.0.1", "[::1]").contains(uri.getHost());
            } catch (IllegalArgumentException exception) {
                return false;
            }
        }

        private static boolean hasText(String value) {
            return value != null && !value.isBlank();
        }
    }
}
