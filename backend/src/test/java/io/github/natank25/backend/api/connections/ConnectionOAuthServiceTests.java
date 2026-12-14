package io.github.natank25.backend.api.connections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.auth.UserRepository;
import io.github.natank25.backend.catalog.CatalogService;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import io.github.natank25.backend.connections.ConnectionOAuthProperties;
import io.github.natank25.backend.connections.ConnectionStatus;
import io.github.natank25.backend.connections.ConnectionTokenEncryption;
import io.github.natank25.backend.connections.ServiceConnection;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@ExtendWith(MockitoExtension.class)
class ConnectionOAuthServiceTests {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final String CLIENT_REDIRECT_URI = "area://oauth/done";

    @Mock
    private OAuthAuthorizationStateService stateService;

    @Mock
    private CatalogServiceRepository catalogServices;

    @Mock
    private ServiceConnectionRepository connections;

    @Mock
    private UserRepository users;

    private ConnectionOAuthProperties properties;
    private ConnectionTokenEncryption encryption;
    private ConnectionOAuthService service;
    private MockRestServiceServer tokenServer;

    @BeforeEach
    void setUp() {
        properties = new ConnectionOAuthProperties();
        properties.setEncryptionKey("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        ConnectionOAuthProperties.Provider provider = createProvider();
        properties.setOauth(Map.of("google", provider));
        encryption = new ConnectionTokenEncryption(properties);

        RestClient.Builder builder = RestClient.builder();
        tokenServer = MockRestServiceServer.bindTo(builder).build();
        service = new ConnectionOAuthService(
                properties, stateService, encryption, catalogServices, connections, users, builder);
    }

    private static ConnectionOAuthProperties.@NonNull Provider createProvider() {
        ConnectionOAuthProperties.Provider provider = new ConnectionOAuthProperties.Provider();
        provider.setAuthorizationUri("https://accounts.example.test/authorize");
        provider.setTokenUri("https://accounts.example.test/token");
        provider.setRedirectUri("https://api.example.test/api/v1/connections/google/callback");
        provider.setClientId("client-id");
        provider.setClientSecret("client-secret");
        provider.setScopes(List.of("profile.read"));
        provider.setAuthorizationParameters(Map.of("access_type", "offline"));
        return provider;
    }

    @Test
    void startBuildsPkceAuthorizationRedirect() {
        when(catalogServices.findById("google")).thenReturn(Optional.of(new CatalogService("google", true)));
        when(stateService.create(USER_ID, "google", CLIENT_REDIRECT_URI))
                .thenReturn(new OAuthAuthorizationStateService.AuthorizationRequest("opaque-state", "pkce-challenge"));

        ConnectionOAuthService.ConnectionAuthorization authorization =
                service.start(USER_ID, "google", CLIENT_REDIRECT_URI);

        assertThat(authorization.location())
                .startsWith("https://accounts.example.test/authorize?")
                .contains("response_type=code", "client_id=client-id", "scope=profile.read")
                .contains("state=opaque-state", "code_challenge=pkce-challenge", "code_challenge_method=S256")
                .contains("access_type=offline");
    }

    private static OAuthAuthorizationStateService.CompletedAuthorizationRequest completed(
            UUID startedBy, String serviceKey, Instant expiresAt) {
        return new OAuthAuthorizationStateService.CompletedAuthorizationRequest(
                startedBy, serviceKey, "a".repeat(43), "authorization-code", expiresAt);
    }

    private void activeUser() {
        User user = mock(User.class);
        when(user.getId()).thenReturn(USER_ID);
        when(user.getDisabledAt()).thenReturn(null);
        when(users.findById(USER_ID)).thenReturn(Optional.of(user));
        when(catalogServices.findById("google")).thenReturn(Optional.of(new CatalogService("google", true)));
    }

    @Test
    void exchangeConnectsTheAccountThatStartedTheAuthorizationWithEncryptedCredentials() {
        when(stateService.consumeCompletion("completion-code"))
                .thenReturn(
                        Optional.of(completed(USER_ID, "google", Instant.now().plusSeconds(60))));
        activeUser();
        when(connections.findByUserIdAndServiceKey(USER_ID, "google")).thenReturn(Optional.empty());
        when(connections.save(any(ServiceConnection.class))).thenAnswer(invocation -> invocation.getArgument(0));
        tokenServer
                .expect(requestTo("https://accounts.example.test/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content()
                        .string(org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.containsString("grant_type=authorization_code"),
                                org.hamcrest.Matchers.containsString("code=authorization-code"),
                                org.hamcrest.Matchers.containsString("code_verifier=" + "a".repeat(43)))))
                .andRespond(withSuccess("""
                    {
                      "access_token": "provider-access-secret",
                      "refresh_token": "provider-refresh-secret",
                      "token_type": "Bearer",
                      "expires_in": 3600,
                      "scope": "profile.read contacts.read"
                    }
                    """, MediaType.APPLICATION_JSON));

        ServiceConnection connection = service.exchange(USER_ID, "google", "completion-code");

        tokenServer.verify();
        assertThat(connection.getUserId()).isEqualTo(USER_ID);
        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.ACTIVE);
        assertThat(connection.getScopes()).containsExactly("profile.read", "contacts.read");
        assertThat(connection.getExpiresAt()).isAfter(Instant.now());
        assertThat(new String(encryption.decrypt(connection.getAccessToken()))).isEqualTo("provider-access-secret");
        assertThat(new String(encryption.decrypt(connection.getRefreshToken()))).isEqualTo("provider-refresh-secret");
        assertThat(new String(connection.getAccessToken())).doesNotContain("provider-access-secret");
        assertThat(new String(connection.getRefreshToken())).doesNotContain("provider-refresh-secret");
    }

    @Test
    void exchangeByAnotherAccountIsRefusedBeforeCallingTheProvider() {
        when(stateService.consumeCompletion("completion-code"))
                .thenReturn(Optional.of(
                        completed(UUID.randomUUID(), "google", Instant.now().plusSeconds(60))));

        assertThatThrownBy(() -> service.exchange(USER_ID, "google", "completion-code"))
                .isInstanceOfSatisfying(AuthException.class, exception -> {
                    assertThat(exception.getStatus()).isEqualTo(org.springframework.http.HttpStatus.FORBIDDEN);
                    assertThat(exception).hasMessage("This authorization was started by another account");
                });

        tokenServer.verify();
        verifyNoInteractions(connections, users);
    }

    @Test
    void exchangeRejectsAnUnknownExpiredOrMismatchedCodeWithoutCallingTheProvider() {
        when(stateService.consumeCompletion("unknown")).thenReturn(Optional.empty());
        when(stateService.consumeCompletion("expired"))
                .thenReturn(
                        Optional.of(completed(USER_ID, "google", Instant.now().minusSeconds(1))));
        when(stateService.consumeCompletion("other-service"))
                .thenReturn(
                        Optional.of(completed(USER_ID, "github", Instant.now().plusSeconds(60))));

        for (String code : List.of("unknown", "expired", "other-service")) {
            assertThatThrownBy(() -> service.exchange(USER_ID, "google", code))
                    .isInstanceOfSatisfying(AuthException.class, exception -> {
                        assertThat(exception.getStatus()).isEqualTo(org.springframework.http.HttpStatus.BAD_REQUEST);
                        assertThat(exception).hasMessage("Invalid or expired connection code");
                    });
        }

        tokenServer.verify();
        verifyNoInteractions(connections);
    }

    @Test
    void exchangeReportsAFailedTokenExchangeAsABadGateway() {
        when(stateService.consumeCompletion("completion-code"))
                .thenReturn(
                        Optional.of(completed(USER_ID, "google", Instant.now().plusSeconds(60))));
        when(users.findById(USER_ID)).thenReturn(Optional.of(mock(User.class)));
        when(catalogServices.findById("google")).thenReturn(Optional.of(new CatalogService("google", true)));
        tokenServer
                .expect(requestTo("https://accounts.example.test/token"))
                .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators.withServerError());

        assertThatThrownBy(() -> service.exchange(USER_ID, "google", "completion-code"))
                .isInstanceOfSatisfying(
                        AuthException.class,
                        exception -> assertThat(exception.getStatus())
                                .isEqualTo(org.springframework.http.HttpStatus.BAD_GATEWAY));

        tokenServer.verify();
        verifyNoInteractions(connections);
    }
}
