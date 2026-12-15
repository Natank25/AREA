package io.github.natank25.backend.connections;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConnectionOAuthPropertiesTests {

    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://api.example.test/api/v1/connections/google/callback",
                "http://localhost:8080/api/v1/connections/google/callback",
                "http://127.0.0.1:8080/api/v1/connections/google/callback",
                "http://[::1]:8080/api/v1/connections/google/callback"
            })
    void acceptsAnHttpsOrLoopbackCallback(String redirectUri) {
        assertThat(properties(redirectUri, "https://accounts.example.test/token")
                        .isConfigurationValid())
                .isTrue();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "http://api.example.test/api/v1/connections/google/callback",
                "http://localhost.example.test/api/v1/connections/google/callback",
                "/api/v1/connections/google/callback"
            })
    void rejectsAPlainHttpCallbackOnAnotherHost(String redirectUri) {
        assertThat(properties(redirectUri, "https://accounts.example.test/token")
                        .isConfigurationValid())
                .isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:8080/token", "http://accounts.example.test/token"})
    void stillRequiresAnHttpsTokenEndpoint(String tokenUri) {
        assertThat(properties("http://localhost:8080/api/v1/connections/google/callback", tokenUri)
                        .isConfigurationValid())
                .isFalse();
    }

    private static ConnectionOAuthProperties properties(String redirectUri, String tokenUri) {
        ConnectionOAuthProperties.Provider provider = new ConnectionOAuthProperties.Provider();
        provider.setAuthorizationUri("https://accounts.example.test/authorize");
        provider.setTokenUri(tokenUri);
        provider.setRedirectUri(redirectUri);
        provider.setClientId("client-id");
        provider.setClientSecret("client-secret");
        provider.setScopes(List.of("https://www.googleapis.com/auth/gmail.send"));
        ConnectionOAuthProperties properties = new ConnectionOAuthProperties();
        properties.setEncryptionKey("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        properties.setOauth(Map.of("google", provider));
        return properties;
    }
}
