package io.github.natank25.backend.connections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

/** {@link ConnectionTokens} with the real database and a mocked provider. */
@TestPropertySource(
        properties = {
            "area.public-url=https://api.example.test",
            // Test-only key: 32 zero bytes, Base64-encoded.
            "area.connections.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "area.connections.oauth.google.client-id=client-id",
            "area.connections.oauth.google.client-secret=client-secret"
        })
@Import(ConnectionTokensIntegrationTests.MockProvider.class)
@ExtendWith(OutputCaptureExtension.class)
class ConnectionTokensIntegrationTests extends EngineIntegrationTest {

    private static final String RECONNECT = "The google connection is no longer valid: connect the service again";

    @TestConfiguration(proxyBeanMethods = false)
    static class MockProvider {

        private final RestClient.Builder builder = RestClient.builder();
        private final MockRestServiceServer server =
                MockRestServiceServer.bindTo(builder).build();

        @Bean
        @Primary
        RestClient.Builder mockProviderBuilder() {
            return builder;
        }

        @Bean
        MockRestServiceServer provider() {
            return server;
        }
    }

    @Autowired
    private ConnectionTokens tokens;

    @Autowired
    private ServiceConnectionRepository connections;

    @Autowired
    private ConnectionTokenEncryption encryption;

    @Autowired
    private MockRestServiceServer provider;

    @Autowired
    private JdbcTemplate jdbc;

    private UUID owner;

    @BeforeEach
    void setUp() {
        provider.reset();
        owner = user();
    }

    @Test
    void refreshesAnExpiringTokenAndStoresItEncrypted() throws Exception {
        connect(Duration.ofSeconds(30), "old-refresh");
        provider.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(content()
                        .formDataContains(Map.of(
                                "grant_type", "refresh_token",
                                "refresh_token", "old-refresh",
                                "client_id", "client-id",
                                "client_secret", "client-secret")))
                .andRespond(json("""
                    {"access_token": "new-access", "refresh_token": "new-refresh", "token_type": "Bearer",
                     "expires_in": 3600, "scope": "mail.read"}
                    """));

        assertThat(tokens.accessToken(owner, "google")).isEqualTo("new-access");
        assertThat(tokens.accessToken(owner, "google"))
                .as("the stored token is used, without another refresh")
                .isEqualTo("new-access");

        provider.verify();
        ServiceConnection saved = saved();
        assertThat(decrypt(saved.getAccessToken())).isEqualTo("new-access");
        assertThat(decrypt(saved.getRefreshToken())).isEqualTo("new-refresh");
        assertThat(new String(saved.getAccessToken(), StandardCharsets.ISO_8859_1))
                .doesNotContain("new-access");
        assertThat(new String(saved.getRefreshToken(), StandardCharsets.ISO_8859_1))
                .doesNotContain("new-refresh");
        assertThat(saved.getScopes()).containsExactly("mail.read");
        assertThat(saved.getExpiresAt()).isAfter(Instant.now().plusSeconds(3000));
        assertThat(saved.getStatus()).isEqualTo(ConnectionStatus.ACTIVE);
    }

    @Test
    void keepsTheRefreshTokenAndScopesWhenTheProviderSendsNone() throws Exception {
        connect(Duration.ofSeconds(30), "old-refresh");
        respond(json("""
            {"access_token": "new-access", "token_type": "Bearer"}
            """));

        assertThat(tokens.accessToken(owner, "google")).isEqualTo("new-access");

        assertThat(decrypt(saved().getRefreshToken())).isEqualTo("old-refresh");
        assertThat(saved().getScopes()).containsExactly("scope.a", "scope.b");
        assertThat(saved().getExpiresAt()).isNull();
    }

    @Test
    void twoRefreshesAtOnceCallTheProviderOnce() throws Exception {
        connect(Duration.ofSeconds(30), "old-refresh");
        CountDownLatch refreshing = new CountDownLatch(1);
        provider.expect(ExpectedCount.once(), requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(request -> {
                    refreshing.countDown();
                    awaitBlockedQuery();
                    return json("""
                        {"access_token": "new-access", "token_type": "Bearer", "expires_in": 3600}
                        """).createResponse(request);
                });

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<String> first = executor.submit(() -> tokens.accessToken(owner, "google"));
            assertThat(refreshing.await(10, TimeUnit.SECONDS)).isTrue();
            Future<String> second = executor.submit(() -> tokens.accessToken(owner, "google"));

            assertThat(first.get(20, TimeUnit.SECONDS)).isEqualTo("new-access");
            assertThat(second.get(20, TimeUnit.SECONDS)).isEqualTo("new-access");
        }
        provider.verify();
    }

    @Test
    void failsForAServiceThatIsNotConnected() {
        assertFailure("The service google is not connected", false);
    }

    @ParameterizedTest
    @ValueSource(strings = {"REVOKED", "EXPIRED", "ERROR"})
    void failsWithoutCallingTheProviderForAnInactiveConnection(ConnectionStatus status) {
        ServiceConnection connection = connect(Duration.ofHours(1), "old-refresh");
        connection.setStatus(status);
        connections.save(connection);

        assertFailure(RECONNECT, false);
        assertThat(saved().getStatus()).isEqualTo(status);
    }

    @Test
    void marksTheConnectionExpiredWhenTheProviderRefusesTheRefreshToken() {
        connect(Duration.ofSeconds(30), "old-refresh");
        respond(withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\": \"invalid_grant\", \"error_description\": \"old-refresh was revoked\"}"));

        assertFailure(RECONNECT, false);

        assertThat(saved().getStatus()).isEqualTo(ConnectionStatus.EXPIRED);
    }

    @Test
    void marksTheConnectionExpiredWhenItHasNoRefreshToken() {
        connect(Duration.ofSeconds(30), null);

        assertFailure(RECONNECT, false);

        assertThat(saved().getStatus()).isEqualTo(ConnectionStatus.EXPIRED);
    }

    @ParameterizedTest
    @CsvSource({"500, true", "503, true", "429, true", "400, false", "401, false", "403, false"})
    void aRefusedRequestIsRetryableOnlyWhenTheProviderIsUnavailable(int status, boolean retryable) {
        connect(Duration.ofSeconds(30), "old-refresh");
        respond(withStatus(HttpStatus.valueOf(status))
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\": \"invalid_client\", \"error_description\": \"old-refresh\"}"));

        assertFailure("Could not refresh the google connection: ", retryable);
        assertUnchanged();
    }

    @Test
    void aNetworkErrorIsRetryable() {
        connect(Duration.ofSeconds(30), "old-refresh");
        respond(withException(new SocketTimeoutException("timed out")));

        assertFailure("Could not refresh the google connection: Provider could not be reached", true);
        assertUnchanged();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"refresh_token\": \"new-refresh\", \"token_type\": \"Bearer\"}",
                "{\"access_token\": \"new-access\", \"token_type\": \"mac\"}",
                "{\"access_token\": \"new-access\", \"token_type\": \"Bearer\", \"expires_in\": \"new-access\"}",
                "new-access is not json"
            })
    void anUnusableResponseIsAPermanentFailure(String body) {
        connect(Duration.ofSeconds(30), "old-refresh");
        respond(json(body));

        assertFailure("Could not refresh the google connection: ", false);
        assertUnchanged();
    }

    /** Checks the failure, and that neither it nor the logs contain a token. */
    private void assertFailure(String message, boolean retryable) {
        ConnectionUnavailableException failure =
                catchThrowableOfType(ConnectionUnavailableException.class, () -> tokens.accessToken(owner, "google"));

        provider.verify();
        assertThat(failure).hasMessageStartingWith(message).hasNoCause();
        assertThat(failure.isRetryable()).isEqualTo(retryable);
        assertThat(failure.getMessage()).doesNotContain("old-access", "old-refresh", "new-access", "new-refresh");
    }

    @AfterEach
    void noTokenIsLogged(CapturedOutput output) {
        assertThat(output.getAll())
                .doesNotContain("old-access", "old-refresh", "new-access", "new-refresh", "client-secret");
    }

    private void assertUnchanged() {
        assertThat(saved().getStatus()).isEqualTo(ConnectionStatus.ACTIVE);
        assertThat(decrypt(saved().getAccessToken())).isEqualTo("old-access");
        assertThat(decrypt(saved().getRefreshToken())).isEqualTo("old-refresh");
    }

    /** Waits until another session is blocked by the row lock of the refresh in progress. */
    private void awaitBlockedQuery() throws IOException {
        Instant deadline = Instant.now().plusSeconds(10);
        while (jdbc.queryForObject(
                        "SELECT count(*) FROM pg_stat_activity WHERE cardinality(pg_blocking_pids(pid)) > 0",
                        Long.class)
                == 0) {
            if (Instant.now().isAfter(deadline)) {
                throw new IOException("The second refresh never waited for the first one");
            }
            LockSupport.parkNanos(Duration.ofMillis(20).toNanos());
        }
    }

    private ServiceConnection connect(Duration lifetime, String refreshToken) {
        ServiceConnection connection = new ServiceConnection(owner, "google");
        connection.setAccessToken(encrypt("old-access"));
        connection.setRefreshToken(refreshToken == null ? null : encrypt(refreshToken));
        connection.setScopes(List.of("scope.a", "scope.b"));
        connection.setExpiresAt(Instant.now().plus(lifetime));
        return connections.save(connection);
    }

    private ServiceConnection saved() {
        return connections.findByUserIdAndServiceKey(owner, "google").orElseThrow();
    }

    private void respond(ResponseCreator response) {
        provider.expect(requestTo("https://oauth2.googleapis.com/token")).andRespond(response);
    }

    private static ResponseCreator json(String body) {
        return withSuccess(body, MediaType.APPLICATION_JSON);
    }

    private byte[] encrypt(String token) {
        return encryption.encrypt(token.getBytes(StandardCharsets.UTF_8));
    }

    private String decrypt(byte[] token) {
        return new String(encryption.decrypt(token), StandardCharsets.UTF_8);
    }
}
