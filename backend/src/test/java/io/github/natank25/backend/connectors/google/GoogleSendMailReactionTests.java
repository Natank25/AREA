package io.github.natank25.backend.connectors.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.natank25.backend.connections.ConnectionOAuthProperties;
import io.github.natank25.backend.connections.ConnectionStatus;
import io.github.natank25.backend.connections.ConnectionTokenEncryption;
import io.github.natank25.backend.connections.ServiceConnection;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GoogleSendMailReactionTests {

    private static final UUID OWNER_ID = UUID.randomUUID();
    private static final String SCOPE = "https://www.googleapis.com/auth/gmail.send";
    private static final String GMAIL_SEND_URI = "https://gmail.googleapis.com/gmail/v1/users/me/messages/send";
    private static final String TOKEN_URI = "https://accounts.example.test/token";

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
    void failsPermanentlyWithoutAConnection() {
        when(connections.findByUserIdAndServiceKey(OWNER_ID, "google")).thenReturn(Optional.empty());

        assertPermanentFailure("Google is not connected for this account");
    }

    @ParameterizedTest
    @EnumSource(value = ConnectionStatus.class, names = "ACTIVE", mode = EnumSource.Mode.EXCLUDE)
    void failsPermanentlyWhenTheConnectionIsNotActive(ConnectionStatus status) {
        ServiceConnection connection =
                activeConnection("access-token", null, Instant.now().plusSeconds(3600));
        connection.setStatus(status);
        when(connections.findByUserIdAndServiceKey(OWNER_ID, "google")).thenReturn(Optional.of(connection));

        assertPermanentFailure("Google is not connected for this account");
    }

    @Test
    void failsPermanentlyWithoutTheGmailSendScope() {
        ServiceConnection connection =
                activeConnection("access-token", null, Instant.now().plusSeconds(3600));
        connection.setScopes(List.of("https://www.googleapis.com/auth/gmail.readonly"));
        when(connections.findByUserIdAndServiceKey(OWNER_ID, "google")).thenReturn(Optional.of(connection));

        assertPermanentFailure("Google connection does not have Gmail send permission; reconnect Google");
    }

    @Test
    void failsPermanentlyOnAMissingRecipient() {
        assertThatThrownBy(() -> reaction.run(context(Map.of("to", " ", "subject", "Hi", "body", "x"))))
                .isInstanceOfSatisfying(StepException.class, exception -> {
                    assertThat(exception.isRetryable()).isFalse();
                    assertThat(exception).hasMessage("google.send_mail needs a non-empty 'to'");
                });
    }

    @Test
    void retriesWhenGmailRateLimits() {
        givenValidAccessToken();
        server.expect(requestTo(GMAIL_SEND_URI)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(this::send).isInstanceOfSatisfying(StepException.class, exception -> {
            assertThat(exception.isRetryable()).isTrue();
            assertThat(exception).hasMessage("Gmail could not send the email (HTTP 429)");
        });
        server.verify();
    }

    @Test
    void doesNotRetryWhenGmailFailsOnItsSide() {
        givenValidAccessToken();
        server.expect(requestTo(GMAIL_SEND_URI)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertPermanentFailure("Gmail send outcome is unknown; check sent mail before retrying");
        server.verify();
    }

    @Test
    void doesNotRetryWhenGmailRejectsTheRequest() {
        givenValidAccessToken();
        server.expect(requestTo(GMAIL_SEND_URI)).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertPermanentFailure(
                "Gmail could not send the email (HTTP 403); check the connection and email configuration");
        server.verify();
    }

    @Test
    void doesNotRetryWhenTheSendConnectionFails() {
        givenValidAccessToken();
        server.expect(requestTo(GMAIL_SEND_URI)).andRespond(withException(new IOException("connection reset")));

        assertPermanentFailure("Gmail send outcome is unknown; check sent mail before retrying");
        server.verify();
    }

    @Test
    void failsPermanentlyWhenGmailReturnsNoMessageId() {
        givenValidAccessToken();
        server.expect(requestTo(GMAIL_SEND_URI)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertPermanentFailure("Gmail returned an invalid send response");
        server.verify();
    }

    @Test
    void failsPermanentlyWhenAnExpiredConnectionHasNoRefreshToken() {
        ServiceConnection connection = activeConnection("expired-access-token", null, Instant.now());
        when(connections.findByUserIdAndServiceKey(OWNER_ID, "google")).thenReturn(Optional.of(connection));

        assertPermanentFailure("Google connection expired; reconnect Google");
        server.verify();
    }

    @Test
    void failsPermanentlyWhenGoogleRejectsTheRefreshToken() {
        givenExpiredAccessToken();
        server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.BAD_REQUEST));

        assertPermanentFailure(
                "Google authorization expired; reconnect Google; check the connection and email configuration");
        server.verify();
        verify(connections, never()).save(any());
    }

    @Test
    void retriesWhenTheRefreshConnectionFails() {
        givenExpiredAccessToken();
        server.expect(requestTo(TOKEN_URI)).andRespond(withException(new IOException("connection reset")));

        assertThatThrownBy(this::send).isInstanceOfSatisfying(StepException.class, exception -> {
            assertThat(exception.isRetryable()).isTrue();
            assertThat(exception).hasMessage("Google token refresh failed temporarily");
        });
        server.verify();
        verify(connections, never()).save(any());
    }

    @Test
    void rejectsARefreshResponseThatIsNotABearerToken() {
        givenExpiredAccessToken();
        server.expect(requestTo(TOKEN_URI))
                .andRespond(withSuccess(
                        "{\"access_token\":\"new-access-token\",\"expires_in\":3600,\"token_type\":\"mac\"}",
                        MediaType.APPLICATION_JSON));

        assertPermanentFailure("Google returned an unsupported token type during refresh");
        server.verify();
        verify(connections, never()).save(any());
    }

    @Test
    void rejectsARefreshResponseWithoutAnAccessToken() {
        givenExpiredAccessToken();
        server.expect(requestTo(TOKEN_URI))
                .andRespond(withSuccess("{\"expires_in\":3600,\"token_type\":\"Bearer\"}", MediaType.APPLICATION_JSON));

        assertPermanentFailure("Google returned an invalid token refresh response");
        server.verify();
        verify(connections, never()).save(any());
    }

    @Test
    void keepsARotatedRefreshToken() throws StepException {
        ServiceConnection connection = givenExpiredAccessToken();
        server.expect(requestTo(TOKEN_URI))
                .andRespond(withSuccess(
                        "{\"access_token\":\"new-access-token\",\"expires_in\":3600,"
                                + "\"token_type\":\"Bearer\",\"refresh_token\":\"rotated-refresh-token\"}",
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(GMAIL_SEND_URI))
                .andRespond(withSuccess("{\"id\":\"sent\"}", MediaType.APPLICATION_JSON));

        send();

        server.verify();
        assertThat(new String(encryption.decrypt(connection.getRefreshToken()), StandardCharsets.UTF_8))
                .isEqualTo("rotated-refresh-token");
        assertThat(connection.getExpiresAt()).isAfter(Instant.now().plusSeconds(3000));
    }

    @Test
    void isNotMarkedIdempotentBecauseItSendsEmail() {
        assertThat(reaction.idempotent()).isFalse();
    }

    private void givenValidAccessToken() {
        ServiceConnection connection =
                activeConnection("access-token", null, Instant.now().plusSeconds(3600));
        when(connections.findByUserIdAndServiceKey(OWNER_ID, "google")).thenReturn(Optional.of(connection));
    }

    private ServiceConnection givenExpiredAccessToken() {
        ServiceConnection connection = activeConnection("expired-access-token", "refresh-token", Instant.now());
        when(connections.findByUserIdAndServiceKey(OWNER_ID, "google")).thenReturn(Optional.of(connection));
        return connection;
    }

    private Map<String, Object> send() throws StepException {
        return reaction.run(context(Map.of("to", "a@b.test", "subject", "Hi", "body", "Body")));
    }

    private void assertPermanentFailure(String message) {
        assertThatThrownBy(this::send).isInstanceOfSatisfying(StepException.class, exception -> {
            assertThat(exception.isRetryable()).isFalse();
            assertThat(exception).hasMessage(message);
        });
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
