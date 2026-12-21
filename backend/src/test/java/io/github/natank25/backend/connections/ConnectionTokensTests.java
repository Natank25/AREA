package io.github.natank25.backend.connections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.natank25.backend.common.AreaProperties;
import io.github.natank25.backend.connectors.google.GoogleService;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.endpoint.OAuth2AccessTokenResponse;
import org.springframework.transaction.PlatformTransactionManager;

/** When {@link ConnectionTokens} refreshes a token. */
class ConnectionTokensTests {

    private static final UUID OWNER = UUID.randomUUID();

    private final ServiceConnectionRepository connections = mock(ServiceConnectionRepository.class);
    private final ConnectionTokenClient tokenClient = mock(ConnectionTokenClient.class);

    private ConnectionTokenEncryption encryption;
    private ConnectionTokens tokens;

    @BeforeEach
    void setUp() {
        ConnectionOAuthProperties.Client credentials = new ConnectionOAuthProperties.Client();
        credentials.setClientId("client-id");
        credentials.setClientSecret("client-secret");
        ConnectionOAuthProperties properties = new ConnectionOAuthProperties();
        properties.setEncryptionKey("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        properties.setOauth(Map.of("google", credentials));
        AreaProperties areaProperties = new AreaProperties();
        areaProperties.setPublicUrl("https://api.example.test");
        encryption = new ConnectionTokenEncryption(properties);
        tokens = new ConnectionTokens(
                connections,
                new ConnectionOAuthClients(List.of(new GoogleService()), properties, areaProperties),
                tokenClient,
                encryption,
                mock(PlatformTransactionManager.class));
        when(tokenClient.refresh(any(), any(), any(), any()))
                .thenReturn(OAuth2AccessTokenResponse.withToken("new-access")
                        .tokenType(OAuth2AccessToken.TokenType.BEARER)
                        .refreshToken("new-refresh")
                        .build());
    }

    @Test
    void returnsATokenWithoutExpirationAsItIs() throws Exception {
        connected(null);

        assertThat(tokens.accessToken(OWNER, "google")).isEqualTo("old-access");
        verifyNoInteractions(tokenClient);
    }

    @Test
    void returnsATokenWithMoreThanAMinuteLeftWithoutLockingTheConnection() throws Exception {
        connected(Duration.ofSeconds(70));

        assertThat(tokens.accessToken(OWNER, "google")).isEqualTo("old-access");
        verifyNoInteractions(tokenClient);
        verify(connections, never()).findByUserIdAndServiceKeyForUpdate(any(), any());
    }

    @Test
    void refreshesATokenWithLessThanAMinuteLeft() throws Exception {
        connected(Duration.ofSeconds(59));

        assertThat(tokens.accessToken(OWNER, "google")).isEqualTo("new-access");
    }

    @Test
    void refreshesAnExpiredToken() throws Exception {
        connected(Duration.ofHours(-1));

        assertThat(tokens.accessToken(OWNER, "google")).isEqualTo("new-access");
    }

    private void connected(Duration lifetime) {
        ServiceConnection connection = new ServiceConnection(OWNER, "google");
        connection.setAccessToken(encryption.encrypt("old-access".getBytes(StandardCharsets.UTF_8)));
        connection.setRefreshToken(encryption.encrypt("old-refresh".getBytes(StandardCharsets.UTF_8)));
        connection.setExpiresAt(lifetime == null ? null : Instant.now().plus(lifetime));
        when(connections.findByUserIdAndServiceKey(OWNER, "google")).thenReturn(Optional.of(connection));
        when(connections.findByUserIdAndServiceKeyForUpdate(OWNER, "google")).thenReturn(Optional.of(connection));
    }
}
