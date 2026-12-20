package io.github.natank25.backend.api.connections;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.common.AreaProperties;
import io.github.natank25.backend.connectors.google.GoogleService;
import io.github.natank25.backend.connectors.timer.TimerService;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.security.oauth2.client.registration.ClientRegistration;

class ConnectionOAuthClientsTests {

    private static final String KEY = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";

    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withInitializer(application -> application.getEnvironment().setActiveProfiles("api"))
            .withUserConfiguration(
                    Properties.class,
                    AreaProperties.class,
                    ConnectionOAuthProperties.class,
                    GoogleService.class,
                    TimerService.class,
                    ConnectionOAuthClients.class);

    private final ApplicationContextRunner configured = context.withPropertyValues(
            "area.public-url=https://api.example.test/",
            "area.connections.encryption-key=" + KEY,
            "area.connections.oauth.google.client-id=id",
            "area.connections.oauth.google.client-secret=secret");

    @EnableConfigurationProperties
    static class Properties {}

    @Test
    void combinesTheConnectorDefinitionWithTheConfiguredCredentials() {
        configured.run(application -> {
            ConnectionOAuthClients.Client client = application
                    .getBean(ConnectionOAuthClients.class)
                    .find("google")
                    .orElseThrow();
            ClientRegistration registration = client.registration();

            assertThat(registration.getClientId()).isEqualTo("id");
            assertThat(registration.getClientSecret()).isEqualTo("secret");
            assertThat(registration.getRedirectUri())
                    .isEqualTo("https://api.example.test/api/v1/connections/google/callback");
            assertThat(registration.getProviderDetails().getTokenUri())
                    .isEqualTo("https://oauth2.googleapis.com/token");
            assertThat(client.authorizationParameters()).containsEntry("access_type", "offline");
        });
    }

    @Test
    void acceptsTheLoopbackAddressWithoutHttps() {
        configured
                .withPropertyValues("area.public-url=http://127.0.0.1:8082")
                .run(application -> assertThat(application
                                .getBean(ConnectionOAuthClients.class)
                                .find("google")
                                .orElseThrow()
                                .registration()
                                .getRedirectUri())
                        .isEqualTo("http://127.0.0.1:8082/api/v1/connections/google/callback"));
    }

    @Test
    void readsTheSettingsFromEnvironmentVariables() {
        context.withInitializer(application -> application
                        .getEnvironment()
                        .getPropertySources()
                        .addFirst(new SystemEnvironmentPropertySource(
                                "test-systemEnvironment",
                                Map.of(
                                        "AREA_PUBLIC_URL", "https://api.example.test",
                                        "AREA_CONNECTIONS_ENCRYPTION_KEY", KEY,
                                        "AREA_CONNECTIONS_OAUTH_GOOGLE_CLIENT_ID", "id",
                                        "AREA_CONNECTIONS_OAUTH_GOOGLE_CLIENT_SECRET", "secret"))))
                .run(application -> assertThat(application
                                .getBean(ConnectionOAuthClients.class)
                                .find("google"))
                        .isPresent());
    }

    @Test
    void aServiceWithoutCredentialsHasNoClientAndNeedsNoOtherSetting() {
        context.withPropertyValues(
                        "area.connections.oauth.google.client-id=", "area.connections.oauth.google.client-secret=")
                .run(application -> assertThat(application
                                .getBean(ConnectionOAuthClients.class)
                                .find("google"))
                        .isEmpty());
    }

    @ParameterizedTest
    @CsvSource({
        "area.connections.oauth.google.client-secret=, google.client-secret is missing",
        "area.connections.oauth.google.client-id=, google.client-id is missing",
        "area.connections.oauth.timer.client-id=id, oauth.timer does not match a service that uses OAuth",
        "area.connections.oauth.unknown.client-id=id, oauth.unknown does not match a service that uses OAuth",
        "area.public-url=, area.public-url is required",
        "area.public-url=http://api.example.test, area.public-url must be an HTTPS address",
        "area.public-url=http://localhost:8082, area.public-url must be an HTTPS address",
        "area.public-url=http://127.0.0.1.example.test, area.public-url must be an HTTPS address",
        "area.public-url=http://127.0.0.1@example.test, area.public-url must be an HTTPS address",
        "area.connections.encryption-key=, area.connections.encryption-key is required",
        "area.connections.encryption-key=???, area.connections.encryption-key is not valid Base64",
        "area.connections.encryption-key=AAAA, area.connections.encryption-key must be 32 bytes long"
    })
    void anInvalidSettingStopsTheStartupAndIsNamed(String property, String message) {
        configured
                .withPropertyValues(property)
                .run(application -> assertThat(application)
                        .getFailure()
                        .rootCause()
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessageContaining(message));
    }
}
