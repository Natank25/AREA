package io.github.natank25.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.natank25.backend.auth.AuthService;
import io.github.natank25.backend.connections.ConnectionStatus;
import io.github.natank25.backend.connections.ServiceConnection;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
import io.github.natank25.backend.connectors.Capability;
import io.github.natank25.backend.connectors.ConditionRunner;
import io.github.natank25.backend.connectors.ConnectorService;
import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.TriggerCapability;
import io.github.natank25.backend.execution.RunnerRegistry;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "management.server.port=0",
            "area.clients.redirect-uris=https://app.example.test/oauth/done,area://oauth/done",
            // Test-only key: 32 zero bytes, Base64-encoded.
            "area.connections.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
        })
@ActiveProfiles("api")
@Import(TestcontainersConfiguration.class)
class ApiRuntimeIntegrationTests {

    @Autowired
    private io.github.natank25.backend.api.connections.OAuthAuthorizationStateService oauthStateService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private RunnerRegistry runners;

    @Autowired
    private List<TriggerCapability> triggerBeans;

    @Autowired
    private List<ReactionRunner> reactionBeans;

    @Autowired
    private List<ConditionRunner> conditionBeans;

    @Autowired
    private List<ConnectorService> connectorServices;

    @Autowired
    private AuthService authService;

    @Autowired
    private ServiceConnectionRepository connectionRepository;

    @Autowired
    private org.springframework.core.env.Environment environment;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Test
    void pingIsAvailableWithoutAuthentication() throws Exception {
        HttpResponse<String> response = get("local.server.port", "/api/v1/ping");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"status\":\"ok\"");
    }

    @Test
    void openApiAndSwaggerUiAreServedUnderApiPrefix() throws Exception {
        assertThat(get("local.server.port", "/api/openapi.json").statusCode()).isEqualTo(200);
        HttpResponse<String> openApi = get("local.server.port", "/api/v1/openapi");
        assertThat(openApi.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared()
                        .readTree(openApi.body())
                        .at("/paths/~1api~1v1~1ping")
                        .isMissingNode())
                .isFalse();

        HttpResponse<String> docs = get("local.server.port", "/api/docs");
        assertThat(docs.statusCode()).isEqualTo(302);
        String swaggerUi = docs.headers().firstValue("Location").orElseThrow();
        assertThat(swaggerUi).startsWith("/api/");
        assertThat(get("local.server.port", swaggerUi).statusCode()).isEqualTo(200);

        HttpResponse<String> swaggerConfig = get("local.server.port", "/api/openapi.json/swagger-config");
        assertThat(swaggerConfig.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared().readTree(swaggerConfig.body()).get("url").asString())
                .isEqualTo("/api/openapi.json");
    }

    /** The routes that answer without a Bearer token; every other route must refuse an anonymous request. */
    private static final Set<String> PUBLIC_OPERATIONS = Set.of(
            "GET /api/v1/ping",
            "GET /api/v1/health",
            "GET /api/v1/openapi",
            "GET /api/v1/catalog",
            "GET /api/v1/oidc/providers",
            "POST /api/v1/auth/register",
            "POST /api/v1/auth/login",
            "GET /api/v1/auth/oidc/{provider}/login",
            "GET /api/v1/auth/oidc/{provider}/callback",
            "POST /api/v1/auth/oidc/exchange",
            "GET /api/v1/connections/{service}/callback");

    @Test
    void everyRouteRequiresABearerTokenUnlessItIsPublic() throws Exception {
        JsonNode paths = JsonMapper.shared()
                .readTree(get("local.server.port", "/api/openapi.json").body())
                .at("/paths");
        URI apiUri = URI.create("http://localhost:" + environment.getProperty("local.server.port"));
        Set<String> publicOperations = new java.util.TreeSet<>();

        for (var path : paths.properties()) {
            for (var operation : path.getValue().properties()) {
                String method = operation.getKey().toUpperCase(java.util.Locale.ROOT);
                String name = method + " " + path.getKey();
                if (operation.getValue().at("/security").isMissingNode()) {
                    publicOperations.add(name);
                    continue;
                }
                String concretePath = path.getKey()
                        .replaceAll("\\{[^}]+}", java.util.UUID.randomUUID().toString());
                HttpResponse<String> response = httpClient.send(
                        HttpRequest.newBuilder(apiUri.resolve(concretePath))
                                .header("Content-Type", "application/json")
                                .method(method, HttpRequest.BodyPublishers.ofString("{}"))
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
                assertThat(response.statusCode()).as(name).isEqualTo(401);
                assertThat(response.body()).as(name).contains("A valid Bearer token is required");
            }
        }

        // A route documented without bearerAuth must be deliberately public: listed here and in the security rules.
        assertThat(publicOperations).isEqualTo(new java.util.TreeSet<>(PUBLIC_OPERATIONS));
    }

    @Test
    void legacyOpenApiAndSwaggerUiPathsAreNotServed() throws Exception {
        String username = "legacy-" + java.util.UUID.randomUUID().toString().substring(0, 12);
        authService.register(username, "correct-horse-battery");
        String token = authService.login(username, "correct-horse-battery").token();
        URI apiUri = URI.create("http://localhost:" + environment.getProperty("local.server.port"));

        for (String path : List.of("/v3/api-docs", "/swagger-ui/index.html")) {
            HttpResponse<String> anonymous = get("local.server.port", path);
            HttpResponse<String> signedIn = httpClient.send(
                    HttpRequest.newBuilder(apiUri.resolve(path))
                            .header("Authorization", "Bearer " + token)
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(anonymous.statusCode()).as(path).isEqualTo(401);
            assertThat(signedIn.statusCode()).as(path).isEqualTo(404);
        }
    }

    @Test
    void openApiServerUrlFollowsForwardedHeaders() throws Exception {
        URI uri = URI.create("http://localhost:" + environment.getProperty("local.server.port") + "/api/openapi.json");
        HttpRequest request = HttpRequest.newBuilder(uri)
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "area.example.com")
                .header("X-Forwarded-Port", "443")
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared()
                        .readTree(response.body())
                        .at("/servers/0/url")
                        .asString())
                .isEqualTo("https://area.example.com");
    }

    @Test
    void openApiDocumentsPingMediaTypesAndSchemas() throws Exception {
        JsonNode docs = JsonMapper.shared()
                .readTree(get("local.server.port", "/api/openapi.json").body());
        JsonNode responses = docs.at("/paths/~1api~1v1~1ping/get/responses");
        JsonNode healthResponses = docs.at("/paths/~1api~1v1~1health/get/responses");
        JsonNode catalogResponses = docs.at("/paths/~1api~1v1~1catalog/get/responses");
        JsonNode oidcProvidersResponses = docs.at("/paths/~1api~1v1~1oidc~1providers/get/responses");
        JsonNode registerResponses = docs.at("/paths/~1api~1v1~1auth~1register/post/responses");
        JsonNode loginResponses = docs.at("/paths/~1api~1v1~1auth~1login/post/responses");
        JsonNode logoutResponses = docs.at("/paths/~1api~1v1~1auth~1logout/post/responses");
        JsonNode oidcLogin = docs.at("/paths/~1api~1v1~1auth~1oidc~1{provider}~1login/get");
        JsonNode oidcCallback = docs.at("/paths/~1api~1v1~1auth~1oidc~1{provider}~1callback/get");
        JsonNode meResponses = docs.at("/paths/~1api~1v1~1me/get/responses");
        JsonNode connectionsResponses = docs.at("/paths/~1api~1v1~1connections/get/responses");
        JsonNode disconnectResponses = docs.at("/paths/~1api~1v1~1connections~1{service}/delete/responses");
        JsonNode workflowsResponses = docs.at("/paths/~1api~1v1~1workflows/get/responses");
        JsonNode createWorkflow = docs.at("/paths/~1api~1v1~1workflows/post");
        JsonNode getWorkflow = docs.at("/paths/~1api~1v1~1workflows~1{workflowId}/get");
        JsonNode updateWorkflow = docs.at("/paths/~1api~1v1~1workflows~1{workflowId}/put");
        JsonNode deleteWorkflow = docs.at("/paths/~1api~1v1~1workflows~1{workflowId}/delete");
        JsonNode enableWorkflow = docs.at("/paths/~1api~1v1~1workflows~1{workflowId}~1enable/post");
        JsonNode disableWorkflow = docs.at("/paths/~1api~1v1~1workflows~1{workflowId}~1disable/post");
        JsonNode validateWorkflow = docs.at("/paths/~1api~1v1~1workflows~1validate/post");
        JsonNode runWorkflow = docs.at("/paths/~1api~1v1~1workflows~1{workflowId}~1run/post");
        JsonNode workflowExecutions = docs.at("/paths/~1api~1v1~1workflows~1{workflowId}~1executions/get");
        JsonNode executionDetail = docs.at("/paths/~1api~1v1~1executions~1{executionId}/get");
        JsonNode adminUsers = docs.at("/paths/~1api~1v1~1admin~1users/get");
        JsonNode adminUser = docs.at("/paths/~1api~1v1~1admin~1users~1{userId}/patch");
        JsonNode adminServices = docs.at("/paths/~1api~1v1~1admin~1services/get");
        JsonNode adminService = docs.at("/paths/~1api~1v1~1admin~1services~1{serviceId}/patch");
        JsonNode adminAudit = docs.at("/paths/~1api~1v1~1admin~1audit-events/get");
        JsonNode authorize = docs.at("/paths/~1api~1v1~1connections~1{service}~1authorize/get");
        JsonNode connectionCallback = docs.at("/paths/~1api~1v1~1connections~1{service}~1callback/get");

        assertThat(docs.at("/info/title").asString()).isEqualTo("AREA API");
        assertThat(docs.at("/info/version").asString()).isEqualTo("v1");
        assertThat(docs.at("/components/securitySchemes/bearerAuth/scheme").asString())
                .isEqualTo("bearer");
        assertThat(docs.at("/paths/~1api~1v1~1ping/get/description").asString()).isNotBlank();
        assertThat(docs.at("/paths/~1api~1v1~1health/get/description").asString())
                .contains("omitted");
        assertThat(docs.at("/paths/~1api~1v1~1catalog/get/description").asString())
                .contains("disabled", "loops");
        assertThat(docs.at("/paths/~1api~1v1~1oidc~1providers/get/description").asString())
                .contains("empty array", "never returned");
        assertThat(docs.at("/paths/~1api~1v1~1auth~1register/post/description").asString())
                .contains("immediately activates", "72 UTF-8 bytes");
        assertThat(docs.at("/paths/~1api~1v1~1auth~1register/post/requestBody/content/application~1json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/CredentialsRequest");
        assertThat(docs.at("/components/schemas/CredentialsRequest/properties/username/example")
                        .asString())
                .isEqualTo("alex_dev");
        assertThat(docs.at("/components/schemas/CredentialsRequest/properties/username/minLength")
                        .asInt())
                .isEqualTo(3);
        assertThat(loginResponses
                        .at("/200/content/application~1json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/LoginResponse");
        assertThat(registerResponses
                        .at("/400/content/application~1problem+json/example")
                        .toString())
                .isEqualTo("{\"title\":\"Bad Request\",\"status\":400,\"detail\":\"Invalid request\"}");
        assertThat(registerResponses
                        .at("/400/content/application~1problem+json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/ValidationProblemDetail");
        assertThat(registerResponses.at("/409/description").asString()).contains("already exists");
        assertThat(registerResponses
                        .at("/409/content/application~1problem+json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/ProblemDetail");
        assertThat(registerResponses
                        .at("/409/content/application~1problem+json/example/status")
                        .asInt())
                .isEqualTo(409);
        assertThat(registerResponses.has("401")).isFalse();
        assertThat(loginResponses
                        .at("/401/content/application~1problem+json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/ProblemDetail");
        assertThat(catalogResponses
                        .at("/500/content/application~1problem+json/example/status")
                        .asInt())
                .isEqualTo(500);
        assertThat(docs.at("/components/schemas/CatalogResponse/properties/services/description")
                        .asString())
                .contains("Enabled service");
        assertThat(docs.at("/components/schemas/CatalogResponse/properties/loops/description")
                        .asString())
                .contains("empty");
        assertThat(docs.at("/paths/~1api~1v1~1auth~1logout/post/security/0/bearerAuth")
                        .isArray())
                .isTrue();
        assertThat(docs.at("/paths/~1api~1v1~1me/get/security/0/bearerAuth").isArray())
                .isTrue();
        assertThat(meResponses.has("200")).isTrue();
        assertThat(meResponses.has("401")).isTrue();
        assertThat(docs.at("/paths/~1api~1v1~1connections/get/security/0/bearerAuth")
                        .isArray())
                .isTrue();
        assertThat(connectionsResponses.has("200")).isTrue();
        assertThat(connectionsResponses.has("401")).isTrue();
        assertThat(authorize.get("description").asString()).contains("PKCE", "one-time state");
        assertThat(authorize.at("/security/0/bearerAuth").isArray()).isTrue();
        assertThat(connectionCallback.get("description").asString()).contains("not attached", "exchange");
        assertThat(disconnectResponses.has("204")).isTrue();
        assertThat(createWorkflow.at("/security/0/bearerAuth").isArray()).isTrue();
        assertThat(createWorkflow.at("/responses/201").isMissingNode()).isFalse();
        assertThat(createWorkflow
                        .at("/requestBody/content/application~1json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/CreateWorkflowRequest");
        assertThat(docs.at("/components/schemas/WorkflowNodeRequest/properties/typeKey/example")
                        .asString())
                .isEqualTo("area.manual");
        assertThat(workflowsResponses.has("200")).isTrue();
        assertThat(getWorkflow.at("/security/0/bearerAuth").isArray()).isTrue();
        assertThat(updateWorkflow.at("/responses/200").isMissingNode()).isFalse();
        assertThat(deleteWorkflow.at("/responses/204").isMissingNode()).isFalse();
        assertThat(enableWorkflow.at("/security/0/bearerAuth").isArray()).isTrue();
        assertThat(disableWorkflow.at("/responses/200").isMissingNode()).isFalse();
        assertThat(validateWorkflow.at("/responses/200").isMissingNode()).isFalse();
        assertThat(runWorkflow.at("/responses/202").isMissingNode()).isFalse();
        assertThat(workflowExecutions.at("/security/0/bearerAuth").isArray()).isTrue();
        assertThat(workflowExecutions.at("/responses/200").isMissingNode()).isFalse();
        assertThat(executionDetail.at("/security/0/bearerAuth").isArray()).isTrue();
        assertThat(executionDetail.at("/responses/404").isMissingNode()).isFalse();
        assertThat(adminUsers.at("/security/0/bearerAuth").isArray()).isTrue();
        assertThat(adminUsers.at("/responses/403").isMissingNode()).isFalse();
        assertThat(adminUser.at("/responses/200").isMissingNode()).isFalse();
        assertThat(adminServices.at("/responses/200").isMissingNode()).isFalse();
        assertThat(adminService.at("/responses/404").isMissingNode()).isFalse();
        assertThat(adminAudit.at("/responses/200").isMissingNode()).isFalse();
        assertThat(docs.at("/paths/~1api~1v1~1connections~1{service}/delete/security/0/bearerAuth")
                        .isArray())
                .isTrue();
        assertThat(oidcLogin.get("description").asString()).contains("authorization flow", "OAuth state");
        assertThat(oidcCallback.get("description").asString()).contains("ID-token validation", "provider tokens");

        assertThat(responses.at("/200/content/application~1json/schema/$ref").asString())
                .isEqualTo("#/components/schemas/PingResponse");
        assertThat(responses
                        .at("/500/content/application~1problem+json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/ProblemDetail");
        assertThat(responses.has("400")).isFalse();
        assertThat(docs.at("/components/schemas/PingResponse/properties/status/type")
                        .asString())
                .isEqualTo("string");
        assertThat(docs.at("/components/schemas/ValidationProblemDetail").isMissingNode())
                .isFalse();
        assertThat(healthResponses
                        .at("/200/content/application~1json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/HealthResponse");
        assertThat(healthResponses.has("503")).isTrue();
        assertThat(catalogResponses
                        .at("/200/content/application~1json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/CatalogResponse");
        assertThat(oidcProvidersResponses
                        .at("/200/content/application~1json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/OidcProvidersResponse");
        assertThat(registerResponses.has("201")).isTrue();
        assertThat(loginResponses.has("200")).isTrue();
        assertThat(logoutResponses.has("204")).isTrue();
        assertThat(logoutResponses.has("401")).isTrue();

        // Error responses use the shared problem schema, never the endpoint's success schema.
        assertThat(adminUsers
                        .at("/responses/401/content/application~1problem+json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/ProblemDetail");
        assertThat(adminUsers.at("/responses/403/description").asString())
                .isEqualTo("Administrator privileges are required");
        assertThat(adminUsers.at("/responses/403/content/application~1json").isMissingNode())
                .isTrue();
        assertThat(enableWorkflow
                        .at("/responses/409/content/application~1problem+json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/ProblemDetail");
        assertThat(enableWorkflow.at("/responses/403/description").asString()).isEqualTo("The account is disabled");
        assertThat(meResponses.has("400")).isFalse();
        // The bearer token is documented by the bearerAuth security scheme, not as a header parameter.
        assertThat(docs.at("/paths/~1api~1v1~1me/get/parameters").isMissingNode())
                .isTrue();
        assertThat(logoutResponses.has("403")).isTrue();
        // Admin and auth both define a UserResponse record; each must keep its own schema.
        assertThat(adminUser
                        .at("/responses/200/content/application~1json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/AdminUserResponse");
        assertThat(docs.at("/components/schemas/AdminUserResponse/properties/admin")
                        .isMissingNode())
                .isFalse();
        assertThat(docs.at("/components/schemas/UserResponse/properties/admin").isMissingNode())
                .isTrue();
        // Browser flows send the user back to the client instead of answering with a body.
        assertThat(oidcCallback.at("/responses/302/headers/Location").isMissingNode())
                .isFalse();
        assertThat(oidcCallback.at("/responses/200").isMissingNode()).isTrue();
        assertThat(connectionCallback.at("/responses/302/headers/Location").isMissingNode())
                .isFalse();
        JsonNode connectionExchange = docs.at("/paths/~1api~1v1~1connections~1{service}~1exchange/post");
        assertThat(connectionExchange
                        .at("/responses/200/content/application~1json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/ConnectionResponse");
        assertThat(connectionExchange.at("/security/0/bearerAuth").isArray()).isTrue();
        assertThat(connectionExchange.at("/responses/403").isMissingNode()).isFalse();
        assertThat(authorize
                        .at("/responses/200/content/application~1json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/AuthorizationResponse");
        assertThat(docs.at("/paths/~1api~1v1~1auth~1oidc~1exchange/post/responses/200/content/application~1json"
                                + "/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/LoginResponse");
        // Health reports its own status body when unavailable.
        assertThat(healthResponses
                        .at("/503/content/application~1json/schema/$ref")
                        .asString())
                .isEqualTo("#/components/schemas/HealthResponse");
    }

    @Test
    void healthIsAvailableWithoutExposingComponentDetails() throws Exception {
        HttpResponse<String> response = get("local.server.port", "/api/v1/health");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared().readTree(response.body()).get("status").asString())
                .isEqualTo("UP");
        assertThat(response.body()).doesNotContain("components", "details");
    }

    @Test
    void catalogListsConfirmedServicesAndTheirCapabilities() throws Exception {
        HttpResponse<String> response = get("local.server.port", "/api/v1/catalog");
        JsonNode catalog = JsonMapper.shared().readTree(response.body());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(catalog.at("/services").size()).isEqualTo(3);
        assertThat(catalog.at("/services/0/key").asString()).isEqualTo("area");
        assertThat(catalog.at("/services/1/key").asString()).isEqualTo("google");
        assertThat(catalog.at("/services/1/requiresOauth").asBoolean()).isTrue();
        assertThat(catalog.at("/services/1/reactions/0/key").asString()).isEqualTo("google.send_mail");
        assertThat(catalog.at("/services/2/actions/0/key").asString()).isEqualTo("timer.every");
        assertThat(catalog.at("/conditions/0/key").asString()).isEqualTo("area.contains");
        assertThat(catalog.at("/loops").isArray()).isTrue();
    }

    @Test
    void catalogListsExactlyTheRegisteredRunners() throws Exception {
        JsonNode catalog = JsonMapper.shared()
                .readTree(get("local.server.port", "/api/v1/catalog").body());
        Set<String> actions = new java.util.TreeSet<>();
        Set<String> reactions = new java.util.TreeSet<>();
        Set<String> conditions = new java.util.TreeSet<>();
        for (JsonNode service : catalog.at("/services")) {
            service.at("/actions")
                    .forEach(action -> actions.add(action.at("/key").asString()));
            service.at("/reactions")
                    .forEach(reaction -> reactions.add(reaction.at("/key").asString()));
        }
        catalog.at("/conditions")
                .forEach(condition -> conditions.add(condition.at("/key").asString()));

        // Every service is enabled here, so every runner bean is listed, and nothing else.
        assertThat(actions).isEqualTo(typeKeys(triggerBeans));
        assertThat(reactions).isEqualTo(typeKeys(reactionBeans));
        assertThat(conditions).isEqualTo(typeKeys(conditionBeans));
        for (String typeKey : reactions) {
            assertThatCode(() -> runners.reaction(typeKey))
                    .as("reaction %s has a runner", typeKey)
                    .doesNotThrowAnyException();
        }
        for (String typeKey : conditions) {
            assertThatCode(() -> runners.condition(typeKey))
                    .as("condition %s has a runner", typeKey)
                    .doesNotThrowAnyException();
        }
    }

    @Test
    void everyConnectorServiceHasADatabaseRow() {
        Set<String> rows =
                new java.util.TreeSet<>(jdbcTemplate.queryForList("SELECT key FROM catalog.services", String.class));

        assertThat(rows)
                .containsAll(
                        connectorServices.stream().map(ConnectorService::key).toList());
    }

    private static Set<String> typeKeys(List<? extends Capability> beans) {
        return beans.stream().map(Capability::typeKey).collect(Collectors.toCollection(java.util.TreeSet::new));
    }

    @Test
    void oidcProvidersReturnsEmptyListWhenNoneAreConfigured() throws Exception {
        HttpResponse<String> response = get("local.server.port", "/api/v1/oidc/providers");
        JsonNode providers = JsonMapper.shared().readTree(response.body());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(providers.at("/providers").isArray()).isTrue();
        assertThat(providers.at("/providers").isEmpty()).isTrue();
    }

    @Test
    void oidcLoginRejectsUnknownProviderWithoutAuthentication() throws Exception {
        HttpResponse<String> response = get("local.server.port", "/api/v1/auth/oidc/unknown/login");

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).contains("OIDC provider is not configured");
    }

    @Test
    void oidcIdentityCreatesAccountAndReusesItOnFollowingSignIns() throws Exception {
        String provider = "test-provider";
        String subject = java.util.UUID.randomUUID().toString();

        String firstCode = authService.issueOidcLoginCode(provider, subject);
        String secondCode = authService.issueOidcLoginCode(provider, subject);
        HttpResponse<String> first = exchangeOidcCode(firstCode);
        HttpResponse<String> second = exchangeOidcCode(secondCode);

        assertThat(first.statusCode()).isEqualTo(200);
        assertThat(second.statusCode()).isEqualTo(200);
        assertThat(first.headers().firstValue("Cache-Control")).contains("no-store");
        JsonNode firstBody = JsonMapper.shared().readTree(first.body());
        JsonNode secondBody = JsonMapper.shared().readTree(second.body());
        assertThat(firstBody.at("/tokenType").asString()).isEqualTo("Bearer");
        assertThat(firstBody.at("/accessToken").asString()).isNotBlank();
        assertThat(secondBody.at("/user/id").asString())
                .isEqualTo(firstBody.at("/user/id").asString());
        assertThat(firstBody.at("/user/username").asString()).startsWith("oidc_");
        java.util.UUID userId =
                java.util.UUID.fromString(firstBody.at("/user/id").asString());
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM auth.oidc_identities WHERE provider = ? AND subject = ?",
                        Integer.class,
                        provider,
                        subject))
                .isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM auth.sessions WHERE user_id = ?", Integer.class, userId))
                .isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM auth.oidc_login_codes WHERE user_id = ?", Integer.class, userId))
                .isZero();
    }

    @Test
    void oidcSignInCodeCanBeExchangedOnlyOnce() throws Exception {
        String code = authService.issueOidcLoginCode(
                "test-provider", java.util.UUID.randomUUID().toString());

        assertThat(exchangeOidcCode(code).statusCode()).isEqualTo(200);
        HttpResponse<String> reused = exchangeOidcCode(code);

        assertThat(reused.statusCode()).isEqualTo(400);
        assertThat(reused.body()).contains("Invalid or expired sign-in code");
        assertThat(exchangeOidcCode("unknown-code").statusCode()).isEqualTo(400);
    }

    @Test
    void oidcSignInCodeExpires() throws Exception {
        String code = authService.issueOidcLoginCode(
                "test-provider", java.util.UUID.randomUUID().toString());
        jdbcTemplate.update("UPDATE auth.oidc_login_codes SET expires_at = now() - interval '1 second'");

        HttpResponse<String> expired = exchangeOidcCode(code);

        assertThat(expired.statusCode()).isEqualTo(400);
        assertThat(expired.body()).contains("Invalid or expired sign-in code");
    }

    private HttpResponse<String> exchangeOidcCode(String code) throws Exception {
        URI uri = URI.create(
                "http://localhost:" + environment.getProperty("local.server.port") + "/api/v1/auth/oidc/exchange");
        return httpClient.send(
                HttpRequest.newBuilder(uri)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                JsonMapper.shared().writeValueAsString(java.util.Map.of("code", code))))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void connectionsListsOnlyTheAuthenticatedUsersConnectionsWithoutCredentials() throws Exception {
        String ownerName = "conn-" + java.util.UUID.randomUUID().toString().substring(0, 12);
        String otherName = "conn-" + java.util.UUID.randomUUID().toString().substring(0, 12);
        var owner = authService.register(ownerName, "correct-horse-battery");
        var other = authService.register(otherName, "correct-horse-battery");
        String token = authService.login(ownerName, "correct-horse-battery").token();

        ServiceConnection ownerConnection = new ServiceConnection(owner.getId(), "google");
        ownerConnection.setAccessToken("private-access-token".getBytes(StandardCharsets.UTF_8));
        ownerConnection.setRefreshToken("private-refresh-token".getBytes(StandardCharsets.UTF_8));
        ownerConnection.setScopes(java.util.List.of("gmail.readonly"));
        ownerConnection.setStatus(ConnectionStatus.ACTIVE);
        connectionRepository.save(ownerConnection);

        ServiceConnection otherConnection = new ServiceConnection(other.getId(), "google");
        otherConnection.setScopes(java.util.List.of("drive.readonly"));
        connectionRepository.save(otherConnection);

        URI apiUri = URI.create("http://localhost:" + environment.getProperty("local.server.port"));
        HttpResponse<String> response = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/connections"))
                        .header("Authorization", "Bearer " + token)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Cache-Control")).contains("no-store");
        JsonNode connections = JsonMapper.shared().readTree(response.body()).get("connections");
        assertThat(connections.size()).isEqualTo(1);
        assertThat(connections.get(0).get("serviceKey").asString()).isEqualTo("google");
        assertThat(connections.get(0).get("status").asString()).isEqualTo("active");
        assertThat(connections.get(0).get("scopes").get(0).asString()).isEqualTo("gmail.readonly");
        assertThat(response.body()).doesNotContain("private-access-token", "private-refresh-token", "accessToken");

        HttpResponse<String> unauthenticated = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/connections"))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(unauthenticated.statusCode()).isEqualTo(401);
    }

    @Test
    void serviceAuthorizationRequiresAccountAuthentication() throws Exception {
        HttpResponse<String> response = get("local.server.port", "/api/v1/connections/google/authorize");

        assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void serviceAuthorizationRejectsRedirectUriThatIsNotConfigured() throws Exception {
        String username = "redir-" + java.util.UUID.randomUUID().toString().substring(0, 12);
        authService.register(username, "correct-horse-battery");
        String token = authService.login(username, "correct-horse-battery").token();
        URI uri = URI.create("http://localhost:" + environment.getProperty("local.server.port")
                + "/api/v1/connections/google/authorize?redirectUri=https%3A%2F%2Fevil.example.test%2F");

        HttpResponse<String> response = httpClient.send(
                HttpRequest.newBuilder(uri)
                        .header("Authorization", "Bearer " + token)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("Redirect URI is not allowed");
    }

    @Test
    void serviceCallbackSendsTheUserBackToTheClientThatStartedIt() throws Exception {
        String username = "cb-" + java.util.UUID.randomUUID().toString().substring(0, 12);
        var user = authService.register(username, "correct-horse-battery");
        String state = oauthStateService
                .create(user.getId(), "google", "area://oauth/done")
                .state();

        HttpResponse<String> response = get(
                "local.server.port",
                "/api/v1/connections/google/callback?error=access_denied&state="
                        + java.net.URLEncoder.encode(state, StandardCharsets.UTF_8));

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location"))
                .contains("area://oauth/done?service=google&error=access_denied");
        assertThat(connectionRepository.findByUserIdAndServiceKey(user.getId(), "google"))
                .isEmpty();
    }

    @Test
    void serviceCallbackSendsACompletionCodeInsteadOfConnecting() throws Exception {
        var user = authService.register(
                "cb-" + java.util.UUID.randomUUID().toString().substring(0, 12), "correct-horse-battery");
        String state = oauthStateService
                .create(user.getId(), "google", "area://oauth/done")
                .state();

        HttpResponse<String> response = providerCallback(state, "provider-code");
        HttpResponse<String> replayed = providerCallback(state, "provider-code");

        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location").orElseThrow())
                .startsWith("area://oauth/done?service=google&code=")
                .doesNotContain("provider-code");
        assertThat(replayed.statusCode()).isEqualTo(400);
        assertThat(connectionRepository.findByUserIdAndServiceKey(user.getId(), "google"))
                .isEmpty();
    }

    @Test
    void anotherAccountCannotCompleteAServiceAuthorization() throws Exception {
        String suffix = java.util.UUID.randomUUID().toString().substring(0, 8);
        var attacker = authService.register("attacker-" + suffix, "correct-horse-battery");
        var victim = authService.register("victim-" + suffix, "correct-horse-battery");
        String attackerToken =
                authService.login("attacker-" + suffix, "correct-horse-battery").token();
        String victimToken =
                authService.login("victim-" + suffix, "correct-horse-battery").token();
        // The attacker starts an authorization and has the victim open its URL: the provider then calls back in
        // the victim's browser, which brings the completion code to the victim's client.
        String state = oauthStateService
                .create(attacker.getId(), "google", "area://oauth/done")
                .state();
        String location = providerCallback(state, "victim-provider-code")
                .headers()
                .firstValue("Location")
                .orElseThrow();
        String completionCode = org.springframework.web.util.UriComponentsBuilder.fromUriString(location)
                .build()
                .getQueryParams()
                .getFirst("code");

        HttpResponse<String> byVictim = exchangeConnectionCode(victimToken, completionCode);
        HttpResponse<String> byAttacker = exchangeConnectionCode(attackerToken, completionCode);

        assertThat(byVictim.statusCode()).isEqualTo(403);
        assertThat(byVictim.body()).contains("started by another account");
        assertThat(byAttacker.statusCode()).isEqualTo(400);
        assertThat(connectionRepository.findByUserIdAndServiceKey(attacker.getId(), "google"))
                .isEmpty();
        assertThat(connectionRepository.findByUserIdAndServiceKey(victim.getId(), "google"))
                .isEmpty();
    }

    private HttpResponse<String> providerCallback(String state, String code) throws Exception {
        return get(
                "local.server.port",
                "/api/v1/connections/google/callback?code=" + code + "&state="
                        + java.net.URLEncoder.encode(state, StandardCharsets.UTF_8));
    }

    private HttpResponse<String> exchangeConnectionCode(String token, String code) throws Exception {
        URI apiUri = URI.create("http://localhost:" + environment.getProperty("local.server.port"));
        return httpClient.send(
                jsonRequest(
                        apiUri.resolve("/api/v1/connections/google/exchange"),
                        token,
                        "POST",
                        "{\"code\":\"" + code + "\"}"),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void workflowCreationSavesTheInitialVersionForTheAuthenticatedOwner() throws Exception {
        String username = "workflow-" + java.util.UUID.randomUUID().toString().substring(0, 12);
        var user = authService.register(username, "correct-horse-battery");
        String token = authService.login(username, "correct-horse-battery").token();
        URI apiUri = URI.create("http://localhost:" + environment.getProperty("local.server.port"));
        String definition = """
            {
              "name": "Notify me",
              "nodes": [
                {
                  "key": "trigger",
                  "kind": "action",
                  "typeKey": "area.manual",
                  "config": {},
                  "nextNodeKey": "notify"
                },
                {
                  "key": "notify",
                  "kind": "reaction",
                  "typeKey": "area.notify",
                  "config": {"title": "Workflow started"}
                }
              ]
            }
            """;

        HttpResponse<String> created = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows"))
                        .header("Authorization", "Bearer " + token)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(definition, StandardCharsets.UTF_8))
                        .build(),
                HttpResponse.BodyHandlers.ofString());

        assertThat(created.statusCode()).isEqualTo(201);
        JsonNode response = JsonMapper.shared().readTree(created.body());
        java.util.UUID workflowId = java.util.UUID.fromString(response.get("id").asString());
        java.util.UUID versionId =
                java.util.UUID.fromString(response.get("currentVersionId").asString());
        assertThat(response.get("name").asString()).isEqualTo("Notify me");
        assertThat(response.get("version").asInt()).isEqualTo(1);
        assertThat(response.get("createdAt").isString()).isTrue();
        assertThat(response.get("updatedAt").isString()).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT owner_id FROM workflow.workflows WHERE id = ?", java.util.UUID.class, workflowId))
                .isEqualTo(user.getId());
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT version FROM workflow.workflow_versions WHERE id = ?", Integer.class, versionId))
                .isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM workflow.nodes WHERE version_id = ?", Integer.class, versionId))
                .isEqualTo(2);

        HttpResponse<String> invalid = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows"))
                        .header("Authorization", "Bearer " + token)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                            {"name":"Missing reaction","nodes":[{"key":"trigger","kind":"action","typeKey":"area.manual"}]}
                            """, StandardCharsets.UTF_8))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(invalid.statusCode()).isEqualTo(400);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM workflow.workflows WHERE owner_id = ?", Integer.class, user.getId()))
                .isEqualTo(1);

        HttpResponse<String> unauthenticated = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(definition, StandardCharsets.UTF_8))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(unauthenticated.statusCode()).isEqualTo(401);
    }

    @Test
    void workflowCrudKeepsOwnershipAndImmutableVersions() throws Exception {
        String ownerName = "wf-owner-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        String otherName = "wf-other-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        authService.register(ownerName, "correct-horse-battery");
        authService.register(otherName, "correct-horse-battery");
        String ownerToken =
                authService.login(ownerName, "correct-horse-battery").token();
        String otherToken =
                authService.login(otherName, "correct-horse-battery").token();
        URI apiUri = URI.create("http://localhost:" + environment.getProperty("local.server.port"));
        String initialDefinition = """
            {
              "name": "Version one",
              "nodes": [
                {"key":"trigger","kind":"action","typeKey":"area.manual","nextNodeKey":"notify"},
                {"key":"notify","kind":"reaction","typeKey":"area.notify","config":{"title":"first"}}
              ]
            }
            """;

        HttpResponse<String> created = httpClient.send(
                jsonRequest(apiUri.resolve("/api/v1/workflows"), ownerToken, "POST", initialDefinition),
                HttpResponse.BodyHandlers.ofString());
        assertThat(created.statusCode()).isEqualTo(201);
        JsonNode createdBody = JsonMapper.shared().readTree(created.body());
        String workflowId = createdBody.get("id").asString();
        String firstVersionId = createdBody.get("currentVersionId").asString();

        HttpResponse<String> ownerList = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows"))
                        .header("Authorization", "Bearer " + ownerToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(ownerList.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared()
                        .readTree(ownerList.body())
                        .at("/workflows/0/name")
                        .asString())
                .isEqualTo("Version one");

        HttpResponse<String> otherList = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows"))
                        .header("Authorization", "Bearer " + otherToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(JsonMapper.shared()
                        .readTree(otherList.body())
                        .at("/workflows")
                        .size())
                .isZero();
        HttpResponse<String> forbiddenRead = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows/" + workflowId))
                        .header("Authorization", "Bearer " + otherToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(forbiddenRead.statusCode()).isEqualTo(404);

        HttpResponse<String> read = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows/" + workflowId))
                        .header("Authorization", "Bearer " + ownerToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(read.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared()
                        .readTree(read.body())
                        .at("/nodes/0/config/title")
                        .asString())
                .isEqualTo("first");

        String updatedDefinition = """
            {
              "name": "Version two",
              "nodes": [
                {"key":"trigger","kind":"action","typeKey":"area.manual","nextNodeKey":"notify"},
                {"key":"notify","kind":"reaction","typeKey":"area.notify","config":{"title":"second"}}
              ]
            }
            """;
        HttpResponse<String> updated = httpClient.send(
                jsonRequest(apiUri.resolve("/api/v1/workflows/" + workflowId), ownerToken, "PUT", updatedDefinition),
                HttpResponse.BodyHandlers.ofString());
        assertThat(updated.statusCode()).isEqualTo(200);
        JsonNode updatedBody = JsonMapper.shared().readTree(updated.body());
        assertThat(updatedBody.get("name").asString()).isEqualTo("Version two");
        assertThat(updatedBody.get("version").asInt()).isEqualTo(2);
        assertThat(updatedBody.at("/nodes/0/config/title").asString()).isEqualTo("second");
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM workflow.workflow_versions WHERE workflow_id = ?",
                        Integer.class,
                        java.util.UUID.fromString(workflowId)))
                .isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT config ->> 'title' FROM workflow.nodes WHERE version_id = ? AND node_key = 'notify'",
                        String.class,
                        java.util.UUID.fromString(firstVersionId)))
                .isEqualTo("first");

        HttpResponse<String> deleted = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows/" + workflowId))
                        .header("Authorization", "Bearer " + ownerToken)
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(deleted.statusCode()).isEqualTo(204);
        HttpResponse<String> missing = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows/" + workflowId))
                        .header("Authorization", "Bearer " + ownerToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(missing.statusCode()).isEqualTo(404);
    }

    @Test
    void workflowCanBeValidatedEnabledDisabledAndManuallyTriggered() throws Exception {
        String username = "wf-ops-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        authService.register(username, "correct-horse-battery");
        String token = authService.login(username, "correct-horse-battery").token();
        URI apiUri = URI.create("http://localhost:" + environment.getProperty("local.server.port"));
        Integer workflowCountBeforeValidation =
                jdbcTemplate.queryForObject("SELECT COUNT(*) FROM workflow.workflows", Integer.class);
        String definition = """
            {
              "name": "Manual workflow",
              "nodes": [
                {"key":"trigger","kind":"action","typeKey":"area.manual","nextNodeKey":"notify"},
                {"key":"notify","kind":"reaction","typeKey":"area.notify","config":{"title":"hello"}}
              ]
            }
            """;

        HttpResponse<String> validDraft = httpClient.send(
                jsonRequest(apiUri.resolve("/api/v1/workflows/validate"), token, "POST", """
                    {"nodes":[
                      {"key":"trigger","kind":"action","typeKey":"area.manual","nextNodeKey":"notify"},
                      {"key":"notify","kind":"reaction","typeKey":"area.notify","config":{"title":"hello"}}
                    ]}
                    """),
                HttpResponse.BodyHandlers.ofString());
        assertThat(validDraft.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared().readTree(validDraft.body()).get("valid").asBoolean())
                .isTrue();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM workflow.workflows", Integer.class))
                .isEqualTo(workflowCountBeforeValidation);

        HttpResponse<String> invalidDraft = httpClient.send(
                jsonRequest(apiUri.resolve("/api/v1/workflows/validate"), token, "POST", """
                    {"nodes":[{"key":"trigger","kind":"action","typeKey":"area.manual"}]}
                    """),
                HttpResponse.BodyHandlers.ofString());
        assertThat(invalidDraft.statusCode()).isEqualTo(200);
        JsonNode invalidBody = JsonMapper.shared().readTree(invalidDraft.body());
        assertThat(invalidBody.get("valid").asBoolean()).isFalse();
        assertThat(invalidBody.at("/errors/0").asString()).contains("reaction");

        HttpResponse<String> created = httpClient.send(
                jsonRequest(apiUri.resolve("/api/v1/workflows"), token, "POST", definition),
                HttpResponse.BodyHandlers.ofString());
        String workflowId =
                JsonMapper.shared().readTree(created.body()).get("id").asString();
        URI workflowUri = apiUri.resolve("/api/v1/workflows/" + workflowId);

        HttpResponse<String> enabled = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve(workflowUri + "/enable"))
                        .header("Authorization", "Bearer " + token)
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(enabled.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared().readTree(enabled.body()).get("enabled").asBoolean())
                .isTrue();
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT mode FROM hooks.subscriptions WHERE workflow_id = ?",
                        String.class,
                        java.util.UUID.fromString(workflowId)))
                .isEqualTo("manual");

        HttpResponse<String> triggered = httpClient.send(
                jsonRequest(
                        apiUri.resolve("/api/v1/workflows/" + workflowId + "/run"),
                        token,
                        "POST",
                        "{\"source\":\"web\"}"),
                HttpResponse.BodyHandlers.ofString());
        assertThat(triggered.statusCode()).isEqualTo(202);
        assertThat(JsonMapper.shared()
                        .readTree(triggered.body())
                        .get("executionId")
                        .isString())
                .isTrue();

        HttpResponse<String> disabled = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve(workflowUri + "/disable"))
                        .header("Authorization", "Bearer " + token)
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(disabled.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared().readTree(disabled.body()).get("enabled").asBoolean())
                .isFalse();
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT next_run_at IS NULL FROM hooks.subscriptions WHERE workflow_id = ?",
                        Boolean.class,
                        java.util.UUID.fromString(workflowId)))
                .isTrue();

        HttpResponse<String> triggerDisabled = httpClient.send(
                jsonRequest(apiUri.resolve("/api/v1/workflows/" + workflowId + "/run"), token, "POST", "{}"),
                HttpResponse.BodyHandlers.ofString());
        assertThat(triggerDisabled.statusCode()).isEqualTo(409);

        String scheduledDefinition = """
            {
              "name": "Scheduled workflow",
              "nodes": [
                {"key":"trigger","kind":"action","typeKey":"timer.every","config":{"every":"PT1H"},"nextNodeKey":"notify"},
                {"key":"notify","kind":"reaction","typeKey":"area.notify","config":{"title":"hourly"}}
              ]
            }
            """;
        HttpResponse<String> scheduledCreated = httpClient.send(
                jsonRequest(apiUri.resolve("/api/v1/workflows"), token, "POST", scheduledDefinition),
                HttpResponse.BodyHandlers.ofString());
        String scheduledId =
                JsonMapper.shared().readTree(scheduledCreated.body()).get("id").asString();
        HttpResponse<String> scheduleEnabled = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows/" + scheduledId + "/enable"))
                        .header("Authorization", "Bearer " + token)
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(scheduleEnabled.statusCode()).isEqualTo(200);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT mode FROM hooks.subscriptions WHERE workflow_id = ?",
                        String.class,
                        java.util.UUID.fromString(scheduledId)))
                .isEqualTo("schedule");
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT next_run_at > now() FROM hooks.subscriptions WHERE workflow_id = ?",
                        Boolean.class,
                        java.util.UUID.fromString(scheduledId)))
                .isTrue();
    }

    @Test
    void workflowUsingAnOauthServiceIsEnabledOnlyWithAnActiveConnection() throws Exception {
        String username = "wf-oauth-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        var owner = authService.register(username, "correct-horse-battery");
        String token = authService.login(username, "correct-horse-battery").token();
        URI apiUri = URI.create("http://localhost:" + environment.getProperty("local.server.port"));
        HttpResponse<String> created = httpClient.send(
                jsonRequest(apiUri.resolve("/api/v1/workflows"), token, "POST", """
                    {
                      "name": "Mail workflow",
                      "nodes": [
                        {"key":"trigger","kind":"action","typeKey":"area.manual","nextNodeKey":"mail"},
                        {"key":"mail","kind":"reaction","typeKey":"google.send_mail",
                         "config":{"to":"someone@example.com","subject":"hello","body":"hi"}}
                      ]
                    }
                    """),
                HttpResponse.BodyHandlers.ofString());
        assertThat(created.statusCode()).isEqualTo(201);
        String workflowId =
                JsonMapper.shared().readTree(created.body()).get("id").asString();
        HttpRequest enable = HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows/" + workflowId + "/enable"))
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse<String> notConnected = httpClient.send(enable, HttpResponse.BodyHandlers.ofString());
        assertThat(notConnected.statusCode()).isEqualTo(409);
        assertThat(JsonMapper.shared()
                        .readTree(notConnected.body())
                        .get("detail")
                        .asString())
                .contains("connect the google service");

        ServiceConnection connection = new ServiceConnection(owner.getId(), "google");
        connection.setScopes(java.util.List.of("https://www.googleapis.com/auth/gmail.send"));
        connection.setStatus(ConnectionStatus.REVOKED);
        connection = connectionRepository.save(connection);
        HttpResponse<String> revoked = httpClient.send(enable, HttpResponse.BodyHandlers.ofString());
        assertThat(revoked.statusCode()).isEqualTo(409);

        connection.setStatus(ConnectionStatus.ACTIVE);
        connectionRepository.save(connection);
        HttpResponse<String> connected = httpClient.send(enable, HttpResponse.BodyHandlers.ofString());
        assertThat(connected.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared().readTree(connected.body()).get("enabled").asBoolean())
                .isTrue();
    }

    @Test
    void executionHistoryRoutesReturnRunsOnlyToTheirOwner() throws Exception {
        String ownerName =
                "exec-owner-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        String otherName =
                "exec-other-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        authService.register(ownerName, "correct-horse-battery");
        authService.register(otherName, "correct-horse-battery");
        String ownerToken =
                authService.login(ownerName, "correct-horse-battery").token();
        String otherToken =
                authService.login(otherName, "correct-horse-battery").token();
        URI apiUri = URI.create("http://localhost:" + environment.getProperty("local.server.port"));
        String definition = """
            {
              "name": "Execution history",
              "nodes": [
                {"key":"trigger","kind":"action","typeKey":"area.manual","nextNodeKey":"notify"},
                {"key":"notify","kind":"reaction","typeKey":"area.notify","config":{"title":"hello"}}
              ]
            }
            """;
        HttpResponse<String> created = httpClient.send(
                jsonRequest(apiUri.resolve("/api/v1/workflows"), ownerToken, "POST", definition),
                HttpResponse.BodyHandlers.ofString());
        String workflowId =
                JsonMapper.shared().readTree(created.body()).get("id").asString();
        HttpResponse<String> enabled = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows/" + workflowId + "/enable"))
                        .header("Authorization", "Bearer " + ownerToken)
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(enabled.statusCode()).isEqualTo(200);
        HttpResponse<String> started = httpClient.send(
                jsonRequest(
                        apiUri.resolve("/api/v1/workflows/" + workflowId + "/run"),
                        ownerToken,
                        "POST",
                        "{\"message\":\"run input\"}"),
                HttpResponse.BodyHandlers.ofString());
        assertThat(started.statusCode()).isEqualTo(202);
        String executionId =
                JsonMapper.shared().readTree(started.body()).get("executionId").asString();

        HttpResponse<String> listed = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows/" + workflowId + "/executions"))
                        .header("Authorization", "Bearer " + ownerToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(listed.statusCode()).isEqualTo(200);
        assertThat(listed.headers().firstValue("Cache-Control")).contains("no-store");
        JsonNode executions = JsonMapper.shared().readTree(listed.body()).get("executions");
        assertThat(executions.size()).isEqualTo(1);
        assertThat(executions.get(0).get("id").asString()).isEqualTo(executionId);
        assertThat(executions.get(0).get("workflowId").asString()).isEqualTo(workflowId);
        assertThat(executions.get(0).get("status").asString()).isEqualTo("QUEUED");

        HttpResponse<String> detail = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/executions/" + executionId))
                        .header("Authorization", "Bearer " + ownerToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(detail.statusCode()).isEqualTo(200);
        assertThat(detail.headers().firstValue("Cache-Control")).contains("no-store");
        JsonNode detailBody = JsonMapper.shared().readTree(detail.body());
        assertThat(detailBody.at("/execution/id").asString()).isEqualTo(executionId);
        assertThat(detailBody.at("/execution/status").asString()).isEqualTo("QUEUED");
        assertThat(detailBody.get("steps").isArray()).isTrue();

        HttpResponse<String> otherWorkflowRuns = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/workflows/" + workflowId + "/executions"))
                        .header("Authorization", "Bearer " + otherToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(otherWorkflowRuns.statusCode()).isEqualTo(404);
        HttpResponse<String> otherExecution = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/executions/" + executionId))
                        .header("Authorization", "Bearer " + otherToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(otherExecution.statusCode()).isEqualTo(404);
        HttpResponse<String> unauthenticated = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/executions/" + executionId))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(unauthenticated.statusCode()).isEqualTo(401);
    }

    @Test
    void adminRoutesRequireAdministratorAndAuditAccountAndServiceChanges() throws Exception {
        String adminName = "admin-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        String userName = "managed-" + java.util.UUID.randomUUID().toString().substring(0, 8);
        var administrator = authService.register(adminName, "correct-horse-battery");
        var managedUser = authService.register(userName, "correct-horse-battery");
        jdbcTemplate.update("UPDATE auth.users SET is_admin = true WHERE id = ?", administrator.getId());
        String adminToken =
                authService.login(adminName, "correct-horse-battery").token();
        String userToken = authService.login(userName, "correct-horse-battery").token();
        URI apiUri = URI.create("http://localhost:" + environment.getProperty("local.server.port"));

        HttpResponse<String> denied = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/admin/users"))
                        .header("Authorization", "Bearer " + userToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(denied.statusCode()).isEqualTo(403);

        HttpResponse<String> listedUsers = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/admin/users"))
                        .header("Authorization", "Bearer " + adminToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(listedUsers.statusCode()).isEqualTo(200);
        assertThat(listedUsers.headers().firstValue("Cache-Control")).contains("no-store");
        assertThat(listedUsers.body()).contains(userName, managedUser.getId().toString());
        assertThat(listedUsers.body()).doesNotContain("passwordHash", "password_hash", "accessToken", "refreshToken");

        HttpResponse<String> disabledUser = httpClient.send(
                jsonRequest(
                        apiUri.resolve("/api/v1/admin/users/" + managedUser.getId()),
                        adminToken,
                        "PATCH",
                        "{\"disabled\":true}"),
                HttpResponse.BodyHandlers.ofString());
        assertThat(disabledUser.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared()
                        .readTree(disabledUser.body())
                        .get("disabled")
                        .asBoolean())
                .isTrue();
        HttpResponse<String> disabledLogin = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/me"))
                        .header("Authorization", "Bearer " + userToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(disabledLogin.statusCode()).isEqualTo(403);
        HttpResponse<String> enabledUser = httpClient.send(
                jsonRequest(
                        apiUri.resolve("/api/v1/admin/users/" + managedUser.getId()),
                        adminToken,
                        "PATCH",
                        "{\"disabled\":false}"),
                HttpResponse.BodyHandlers.ofString());
        assertThat(enabledUser.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared()
                        .readTree(enabledUser.body())
                        .get("disabled")
                        .asBoolean())
                .isFalse();

        HttpResponse<String> listedServices = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/admin/services"))
                        .header("Authorization", "Bearer " + adminToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(listedServices.statusCode()).isEqualTo(200);
        assertThat(listedServices.body()).contains("timer", "google", "requiresOauth");
        assertThat(listedServices.body()).doesNotContain("accessToken", "refreshToken", "clientSecret");

        HttpResponse<String> disabledService = httpClient.send(
                jsonRequest(
                        apiUri.resolve("/api/v1/admin/services/google"), adminToken, "PATCH", "{\"disabled\":true}"),
                HttpResponse.BodyHandlers.ofString());
        assertThat(disabledService.statusCode()).isEqualTo(200);
        assertThat(JsonMapper.shared()
                        .readTree(disabledService.body())
                        .get("disabled")
                        .asBoolean())
                .isTrue();
        HttpResponse<String> enabledService = httpClient.send(
                jsonRequest(
                        apiUri.resolve("/api/v1/admin/services/google"), adminToken, "PATCH", "{\"disabled\":false}"),
                HttpResponse.BodyHandlers.ofString());
        assertThat(enabledService.statusCode()).isEqualTo(200);

        HttpResponse<String> audit = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/admin/audit-events?page=0&size=100"))
                        .header("Authorization", "Bearer " + adminToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(audit.statusCode()).isEqualTo(200);
        assertThat(audit.headers().firstValue("Cache-Control")).contains("no-store");
        JsonNode auditBody = JsonMapper.shared().readTree(audit.body());
        assertThat(auditBody.at("/events").toString())
                .contains("user.disable", "user.enable", "service.disable", "service.enable");
        assertThat(auditBody.at("/events/0/actorId").asString())
                .isEqualTo(administrator.getId().toString());

        HttpResponse<String> invalidPage = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/admin/audit-events?size=101"))
                        .header("Authorization", "Bearer " + adminToken)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(invalidPage.statusCode()).isEqualTo(400);

        HttpResponse<String> missingUser = httpClient.send(
                jsonRequest(
                        apiUri.resolve("/api/v1/admin/users/" + java.util.UUID.randomUUID()),
                        adminToken,
                        "PATCH",
                        "{\"disabled\":true}"),
                HttpResponse.BodyHandlers.ofString());
        assertThat(missingUser.statusCode()).isEqualTo(404);
    }

    private HttpRequest jsonRequest(URI uri, String token, String method, String body) {
        return HttpRequest.newBuilder(uri)
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
    }

    @Test
    void serviceCallbackRejectsMissingOrUnknownOauthState() throws Exception {
        HttpResponse<String> response = get("local.server.port", "/api/v1/connections/google/callback?code=example");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("Invalid or expired OAuth state");
    }

    @Test
    void disconnectRemovesOnlyTheAuthenticatedUsersConnectionAndIsIdempotent() throws Exception {
        String ownerName = "del-" + java.util.UUID.randomUUID().toString().substring(0, 12);
        String otherName = "del-" + java.util.UUID.randomUUID().toString().substring(0, 12);
        var owner = authService.register(ownerName, "correct-horse-battery");
        var other = authService.register(otherName, "correct-horse-battery");
        String token = authService.login(ownerName, "correct-horse-battery").token();

        ServiceConnection ownerConnection = new ServiceConnection(owner.getId(), "google");
        ownerConnection.setAccessToken("owner-access-secret".getBytes(StandardCharsets.UTF_8));
        ownerConnection.setRefreshToken("owner-refresh-secret".getBytes(StandardCharsets.UTF_8));
        connectionRepository.save(ownerConnection);
        connectionRepository.save(new ServiceConnection(other.getId(), "google"));

        URI apiUri = URI.create("http://localhost:" + environment.getProperty("local.server.port"));
        HttpRequest deleteRequest = HttpRequest.newBuilder(apiUri.resolve("/api/v1/connections/google"))
                .header("Authorization", "Bearer " + token)
                .DELETE()
                .build();
        HttpResponse<String> response = httpClient.send(deleteRequest, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(204);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM connections.service_connections WHERE user_id = ?",
                        Integer.class,
                        owner.getId()))
                .isZero();
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM connections.service_connections WHERE user_id = ? AND service_key ="
                                + " 'google'",
                        Integer.class,
                        other.getId()))
                .isEqualTo(1);

        HttpResponse<String> repeatedDelete = httpClient.send(deleteRequest, HttpResponse.BodyHandlers.ofString());
        assertThat(repeatedDelete.statusCode()).isEqualTo(204);

        HttpResponse<String> unauthenticated = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/connections/google"))
                        .DELETE()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(unauthenticated.statusCode()).isEqualTo(401);
    }

    @Test
    void registrationLoginAndLogoutManageAHashedSession() throws Exception {
        String username = "auth-" + java.util.UUID.randomUUID().toString().substring(0, 12);
        String credentials = "{\"username\":\"" + username + "\",\"password\":\"correct-horse-battery\"}";
        URI apiUri = URI.create("http://localhost:" + environment.getProperty("local.server.port"));

        HttpResponse<String> registration = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/auth/register"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(credentials, StandardCharsets.UTF_8))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(registration.statusCode()).isEqualTo(201);
        JsonNode registeredUser = JsonMapper.shared().readTree(registration.body());
        assertThat(registeredUser.get("username").asString()).isEqualTo(username);
        assertThat(registration.body()).doesNotContain("password", "token");
        java.util.UUID userId =
                java.util.UUID.fromString(registeredUser.get("id").asString());
        String passwordHash =
                jdbcTemplate.queryForObject("SELECT password_hash FROM auth.users WHERE id = ?", String.class, userId);
        assertThat(passwordHash).startsWith("$2a$").doesNotContain("correct-horse-battery");

        HttpResponse<String> duplicateRegistration = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/auth/register"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(credentials, StandardCharsets.UTF_8))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(duplicateRegistration.statusCode()).isEqualTo(409);

        HttpResponse<String> invalidLogin = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/auth/login"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                "{\"username\":\"" + username + "\",\"password\":\"wrong-password\"}",
                                StandardCharsets.UTF_8))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(invalidLogin.statusCode()).isEqualTo(401);

        HttpResponse<String> login = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/auth/login"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(credentials, StandardCharsets.UTF_8))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(login.statusCode()).isEqualTo(200);
        JsonNode loginBody = JsonMapper.shared().readTree(login.body());
        assertThat(login.headers().firstValue("Cache-Control")).contains("no-store");
        String token = loginBody.get("accessToken").asString();
        assertThat(loginBody.get("tokenType").asString()).isEqualTo("Bearer");
        assertThat(token).isNotBlank();
        String tokenHash = jdbcTemplate.queryForObject(
                "SELECT token_hash FROM auth.sessions WHERE user_id = ?", String.class, userId);
        assertThat(tokenHash).isNotEqualTo(token);
        assertThat(loginBody.at("/user/username").asString()).isEqualTo(username);

        HttpResponse<String> currentUser = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/me"))
                        .header("Authorization", "Bearer " + token)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(currentUser.statusCode()).isEqualTo(200);
        assertThat(currentUser.headers().firstValue("Cache-Control")).contains("no-store");
        JsonNode currentUserBody = JsonMapper.shared().readTree(currentUser.body());
        assertThat(currentUserBody.get("id").asString()).isEqualTo(userId.toString());
        assertThat(currentUserBody.get("username").asString()).isEqualTo(username);
        assertThat(currentUserBody.has("email")).isFalse();
        assertThat(currentUserBody.has("passwordHash")).isFalse();

        HttpResponse<String> unauthenticatedMe = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/me")).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(unauthenticatedMe.statusCode()).isEqualTo(401);
        assertThat(JsonMapper.shared()
                        .readTree(unauthenticatedMe.body())
                        .get("detail")
                        .asString())
                .isEqualTo("A valid Bearer token is required");

        HttpResponse<String> unauthenticatedLogout = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/auth/logout"))
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(unauthenticatedLogout.statusCode()).isEqualTo(401);
        assertThat(JsonMapper.shared()
                        .readTree(unauthenticatedLogout.body())
                        .get("detail")
                        .asString())
                .isEqualTo("A valid Bearer token is required");

        HttpResponse<String> logout = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/auth/logout"))
                        .header("Authorization", "Bearer " + token)
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(logout.statusCode()).isEqualTo(204);
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT revoked_at IS NOT NULL FROM auth.sessions WHERE user_id = ?", Boolean.class, userId))
                .isTrue();

        HttpResponse<String> repeatedLogout = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/auth/logout"))
                        .header("Authorization", "Bearer " + token)
                        .POST(HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(repeatedLogout.statusCode()).isEqualTo(401);

        HttpResponse<String> revokedSessionMe = httpClient.send(
                HttpRequest.newBuilder(apiUri.resolve("/api/v1/me"))
                        .header("Authorization", "Bearer " + token)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(revokedSessionMe.statusCode()).isEqualTo(401);
    }

    @Test
    void flywayRecordsInitialMigration() {
        Integer appliedMigrations = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '1'", Integer.class);

        assertThat(appliedMigrations).isEqualTo(1);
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

    private HttpResponse<String> get(String portProperty, String path) throws Exception {
        URI uri = URI.create("http://localhost:" + environment.getProperty(portProperty) + path);
        return httpClient.send(HttpRequest.newBuilder(uri).GET().build(), HttpResponse.BodyHandlers.ofString());
    }
}
