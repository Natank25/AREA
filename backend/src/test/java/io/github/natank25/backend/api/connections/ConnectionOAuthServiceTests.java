package io.github.natank25.backend.api.connections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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
import io.github.natank25.backend.connections.ConnectionStatus;
import io.github.natank25.backend.connections.ServiceConnection;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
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
        ConnectionOAuthProperties.Provider provider = new ConnectionOAuthProperties.Provider();
        provider.setAuthorizationUri("https://accounts.example.test/authorize");
        provider.setTokenUri("https://accounts.example.test/token");
        provider.setRedirectUri("https://api.example.test/api/v1/connections/google/callback");
        provider.setClientId("client-id");
        provider.setClientSecret("client-secret");
        provider.setScopes(List.of("profile.read"));
        provider.setAuthorizationParameters(Map.of("access_type", "offline"));
        properties.setOauth(Map.of("google", provider));
        encryption = new ConnectionTokenEncryption(properties);

        RestClient.Builder builder = RestClient.builder();
        tokenServer = MockRestServiceServer.bindTo(builder).build();
        service = new ConnectionOAuthService(
                properties, stateService, encryption, catalogServices, connections, users, builder);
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

    @Test
    void callbackExchangesCodeAndPersistsOnlyEncryptedCredentials() {
        String verifier = "a".repeat(43);
        when(stateService.consume("opaque-state"))
                .thenReturn(Optional.of(new OAuthAuthorizationStateService.ConsumedAuthorizationRequest(
                        USER_ID, "google", verifier, Instant.now().plusSeconds(60), CLIENT_REDIRECT_URI)));
        User user = mock(User.class);
        when(user.getId()).thenReturn(USER_ID);
        when(user.getDisabledAt()).thenReturn(null);
        when(users.findById(USER_ID)).thenReturn(Optional.of(user));
        when(catalogServices.findById("google")).thenReturn(Optional.of(new CatalogService("google", true)));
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
                                org.hamcrest.Matchers.containsString("code_verifier=" + verifier))))
                .andRespond(withSuccess("""
                    {
                      "access_token": "provider-access-secret",
                      "refresh_token": "provider-refresh-secret",
                      "token_type": "Bearer",
                      "expires_in": 3600,
                      "scope": "profile.read contacts.read"
                    }
                    """, MediaType.APPLICATION_JSON));

        ConnectionOAuthService.CompletedAuthorization completed =
                service.complete("google", "authorization-code", "opaque-state", null);
        ServiceConnection connection = completed.connection();

        tokenServer.verify();
        assertThat(completed.clientRedirectUri()).isEqualTo(CLIENT_REDIRECT_URI);
        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.ACTIVE);
        assertThat(connection.getScopes()).containsExactly("profile.read", "contacts.read");
        assertThat(connection.getExpiresAt()).isAfter(Instant.now());
        assertThat(new String(encryption.decrypt(connection.getAccessToken()))).isEqualTo("provider-access-secret");
        assertThat(new String(encryption.decrypt(connection.getRefreshToken()))).isEqualTo("provider-refresh-secret");
        assertThat(new String(connection.getAccessToken())).doesNotContain("provider-access-secret");
        assertThat(new String(connection.getRefreshToken())).doesNotContain("provider-refresh-secret");
    }

    @Test
    void callbackRejectsUnknownStateWithoutCallingProvider() {
        when(stateService.consume("unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.complete("google", "code", "unknown", null))
                .isInstanceOf(AuthException.class)
                .hasMessage("Invalid or expired OAuth state");

        tokenServer.verify();
    }

    @Test
    void callbackSendsProviderRefusalBackToTheClientWithoutCallingProvider() {
        when(stateService.consume("opaque-state"))
                .thenReturn(Optional.of(new OAuthAuthorizationStateService.ConsumedAuthorizationRequest(
                        USER_ID, "google", "a".repeat(43), Instant.now().plusSeconds(60), CLIENT_REDIRECT_URI)));

        assertThatThrownBy(() -> service.complete("google", null, "opaque-state", "access_denied"))
                .isInstanceOfSatisfying(ConnectionAuthorizationFailure.class, failure -> {
                    assertThat(failure.clientRedirectUri()).isEqualTo(CLIENT_REDIRECT_URI);
                    assertThat(failure.error()).isEqualTo(ConnectionAuthorizationFailure.ACCESS_DENIED);
                });

        tokenServer.verify();
    }

    @Test
    void callbackSendsFailedTokenExchangeBackToTheClient() {
        when(stateService.consume("opaque-state"))
                .thenReturn(Optional.of(new OAuthAuthorizationStateService.ConsumedAuthorizationRequest(
                        USER_ID, "google", "a".repeat(43), Instant.now().plusSeconds(60), CLIENT_REDIRECT_URI)));
        User user = mock(User.class);
        when(users.findById(USER_ID)).thenReturn(Optional.of(user));
        when(catalogServices.findById("google")).thenReturn(Optional.of(new CatalogService("google", true)));
        tokenServer
                .expect(requestTo("https://accounts.example.test/token"))
                .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators.withServerError());

        assertThatThrownBy(() -> service.complete("google", "authorization-code", "opaque-state", null))
                .isInstanceOfSatisfying(ConnectionAuthorizationFailure.class, failure -> {
                    assertThat(failure.clientRedirectUri()).isEqualTo(CLIENT_REDIRECT_URI);
                    assertThat(failure.error()).isEqualTo(ConnectionAuthorizationFailure.PROVIDER_ERROR);
                });
        tokenServer.verify();
    }
}
