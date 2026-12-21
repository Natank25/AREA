package io.github.natank25.backend;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.connections.ConnectionOAuthClients;
import io.github.natank25.backend.connections.ConnectionTokens;
import io.github.natank25.backend.worker.ExecutionWorker;
import io.github.natank25.backend.worker.TriggerWorker;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Set;
import java.util.stream.Collectors;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "management.server.port=0",
            "area.public-url=https://api.example.test",
            // Test-only key: 32 zero bytes, Base64-encoded.
            "area.connections.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
            "area.connections.oauth.google.client-id=client-id",
            "area.connections.oauth.google.client-secret=client-secret"
        })
@ActiveProfiles("worker")
@Import(TestcontainersConfiguration.class)
@DirtiesContext // closes the worker, so it does not take the jobs of later tests
class WorkerRuntimeIntegrationTests {

    @Autowired
    private Environment environment;

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Autowired
    private ExecutionWorker executionWorker;

    @Autowired
    private TriggerWorker triggerWorker;

    @Autowired
    private org.springframework.context.ApplicationContext applicationContext;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void workersAreActiveWithoutApplicationHandlers() {
        assertThat(executionWorker).isNotNull();
        assertThat(triggerWorker).isNotNull();
        assertThat(handlerMapping.getHandlerMethods().values()).noneMatch(this::isApplicationOrSpringdocHandler);

        Set<String> mappedPaths = handlerMapping.getHandlerMethods().keySet().stream()
                .flatMap(mapping -> mapping.getPatternValues().stream())
                .collect(Collectors.toSet());
        assertThat(mappedPaths)
                .noneMatch(path -> path.startsWith("/api/openapi.json")
                        || path.startsWith("/api/docs")
                        || path.startsWith("/api/swagger-ui"));
    }

    @Test
    void givesRunnersTheTokensOfConfiguredServices() {
        assertThat(applicationContext.getBeansOfType(ConnectionTokens.class)).hasSize(1);
        assertThat(applicationContext.getBean(ConnectionOAuthClients.class).find("google"))
                .isPresent();
    }

    @Test
    void doesNotConfigureFlyway() {
        assertThat(applicationContext.getBeansOfType(Flyway.class)).isEmpty();
    }

    @Test
    void readinessProbeIsAvailableOnManagementPort() throws Exception {
        HttpResponse<String> response = get("local.management.port", "/actuator/health/readiness");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }

    @Test
    void livenessProbeIsAvailableOnManagementPort() throws Exception {
        HttpResponse<String> response = get("local.management.port", "/actuator/health/liveness");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"UP\"");
    }

    @Test
    void unauthenticatedRequestsRetainDefaultWorkerSecurity() throws Exception {
        HttpResponse<String> response = get("local.server.port", "/api/v1/ping");

        assertThat(response.statusCode()).isIn(302, 401);
    }

    private boolean isApplicationOrSpringdocHandler(HandlerMethod handlerMethod) {
        String packageName = handlerMethod.getBeanType().getPackageName();
        return packageName.startsWith("io.github.natank25.backend") || packageName.startsWith("org.springdoc");
    }

    private HttpResponse<String> get(String portProperty, String path) throws Exception {
        URI uri = URI.create("http://localhost:" + environment.getProperty(portProperty) + path);
        return httpClient.send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
}
