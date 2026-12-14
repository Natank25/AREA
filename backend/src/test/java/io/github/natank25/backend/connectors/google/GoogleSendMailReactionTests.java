package io.github.natank25.backend.connectors.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.natank25.backend.connections.ConnectionOAuthProperties;
import io.github.natank25.backend.connections.ConnectionStatus;
import io.github.natank25.backend.connections.ConnectionTokenEncryption;
import io.github.natank25.backend.connections.ServiceConnection;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GoogleSendMailReactionTests {

    private static final UUID OWNER_ID = UUID.randomUUID();
    private static final String SCOPE = "https://www.googleapis.com/auth/gmail.send";

    private ServiceConnectionRepository connections;
    private ConnectionOAuthProperties properties;
    private ConnectionTokenEncryption encryption;
    private GoogleSendMailReaction reaction;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        connections = mock(ServiceConnectionRepository.class);
        properties = new ConnectionOAuthProperties();
        properties.setEncryptionKey("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        properties.setOauth(Map.of("google", provider()));
        encryption = new ConnectionTokenEncryption(properties);

        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        reaction = new GoogleSendMailReaction(connections, encryption, properties, builder);
    }

    @Test
    void sendsPlainTextThroughTheConnectedGoogleAccount() throws StepException {
        ServiceConnection connection =
                activeConnection("access-token", null, Instant.now().plusSeconds(3600));
        when(connections.findByUserIdAndServiceKey(OWNER_ID, "google")).thenReturn(Optional.of(connection));
        String rawMessage = "To: person@example.com\r\n"
                + "Subject: Status\r\n"
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: text/plain; charset=UTF-8\r\n"
                + "Content-Transfer-Encoding: base64\r\n"
                + "\r\n"
                + Base64.getEncoder().encodeToString("Résumé terminé".getBytes(StandardCharsets.UTF_8));
        String encodedMessage =
                Base64.getUrlEncoder().withoutPadding().encodeToString(rawMessage.getBytes(StandardCharsets.UTF_8));
        server.expect(requestTo("https://gmail.googleapis.com/gmail/v1/users/me/messages/send"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(request -> assertThat(request.getHeaders().getFirst("Authorization"))
                        .isEqualTo("Bearer access-token"))
                .andExpect(content().json("{\"raw\":\"" + encodedMessage + "\"}"))
                .andRespond(withSuccess("{\"id\":\"gmail-message-id\"}", MediaType.APPLICATION_JSON));

        Map<String, Object> output = reaction.run(context(Map.of(
                "to", "person@example.com",
                "subject", "Status",
                "body", "Résumé terminé")));

        server.verify();
        assertThat(output).isEqualTo(Map.of("messageId", "gmail-message-id"));
    }

    @Test
    void refreshesExpiredCredentialsBeforeSending() throws StepException {
        ServiceConnection connection = activeConnection("expired-access-token", "refresh-token", Instant.now());
        when(connections.findByUserIdAndServiceKey(OWNER_ID, "google")).thenReturn(Optional.of(connection));
        server.expect(requestTo("https://accounts.example.test/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content()
                        .string(org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("grant_type=refresh_token"),
                                org.hamcrest.Matchers.containsString("refresh_token=refresh-token"))))
                .andRespond(withSuccess(
                        "{\"access_token\":\"new-access-token\",\"expires_in\":3600,\"token_type\":\"Bearer\"}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://gmail.googleapis.com/gmail/v1/users/me/messages/send"))
                .andExpect(request -> assertThat(request.getHeaders().getFirst("Authorization"))
                        .isEqualTo("Bearer new-access-token"))
                .andRespond(withSuccess("{\"id\":\"sent-after-refresh\"}", MediaType.APPLICATION_JSON));

        Map<String, Object> output = reaction.run(context(Map.of("to", "a@b.test", "subject", "Hi", "body", "Body")));

        server.verify();
        assertThat(output).isEqualTo(Map.of("messageId", "sent-after-refresh"));
        assertThat(new String(encryption.decrypt(connection.getAccessToken()), StandardCharsets.UTF_8))
                .isEqualTo("new-access-token");
        verify(connections).save(connection);
    }

    @Test
    void rejectsHeaderInjectionBeforeCallingGmail() {
        ServiceConnection connection =
                activeConnection("access-token", null, Instant.now().plusSeconds(3600));
        when(connections.findByUserIdAndServiceKey(OWNER_ID, "google")).thenReturn(Optional.of(connection));

        assertThatThrownBy(() -> reaction.run(context(
                        Map.of("to", "person@example.com", "subject", "Hi\r\nBcc: other@example.com", "body", "x"))))
                .isInstanceOfSatisfying(StepException.class, exception -> {
                    assertThat(exception.isRetryable()).isFalse();
                    assertThat(exception).hasMessage("google.send_mail 'subject' must not contain line breaks");
                });
        server.verify();
    }

    @Test
    void isNotMarkedIdempotentBecauseItSendsEmail() {
        assertThat(reaction.idempotent()).isFalse();
    }

    private ServiceConnection activeConnection(String accessToken, String refreshToken, Instant expiresAt) {
        ServiceConnection connection = new ServiceConnection(OWNER_ID, "google");
        connection.setStatus(ConnectionStatus.ACTIVE);
        connection.setScopes(List.of(SCOPE));
        connection.setAccessToken(encryption.encrypt(accessToken.getBytes(StandardCharsets.UTF_8)));
        if (refreshToken != null) {
            connection.setRefreshToken(encryption.encrypt(refreshToken.getBytes(StandardCharsets.UTF_8)));
        }
        connection.setExpiresAt(expiresAt);
        return connection;
    }

    private static ConnectionOAuthProperties.Provider provider() {
        ConnectionOAuthProperties.Provider provider = new ConnectionOAuthProperties.Provider();
        provider.setAuthorizationUri("https://accounts.example.test/authorize");
        provider.setTokenUri("https://accounts.example.test/token");
        provider.setRedirectUri("https://api.example.test/api/v1/connections/google/callback");
        provider.setClientId("client-id");
        provider.setClientSecret("client-secret");
        provider.setScopes(List.of(SCOPE));
        return provider;
    }

    private static StepContext context(Map<String, Object> config) {
        return new StepContext(UUID.randomUUID(), OWNER_ID, "send-mail", config);
    }
}
