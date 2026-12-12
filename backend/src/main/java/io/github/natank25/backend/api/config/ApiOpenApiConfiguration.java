package io.github.natank25.backend.api.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.method.HandlerMethod;

/**
 * Documents the API metadata and the RFC 9457 error responses produced by {@link ApiProblemDetailAdvice}.
 *
 * <p>Controllers only declare the statuses specific to an endpoint, with a description and no content. Request
 * and success schemas are inferred by springdoc from the Java records. Every error response is pointed at the
 * shared {@value #PROBLEM_DETAIL} schema, and the responses common to many endpoints are added here: 400 for
 * operations that accept input, 401 and 403 for operations secured with {@value #BEARER_AUTH}, and 500 for all.
 * An error response that really returns the method's return type is marked with
 * {@code @ApiResponse(useReturnTypeSchema = true)} and is left untouched. An endpoint that cannot produce one of
 * the shared responses leaves it out with {@link OmitDefaultApiResponses}.
 */
@Configuration(proxyBeanMethods = false)
@Profile("api")
class ApiOpenApiConfiguration {

    static final String PROBLEM_DETAIL = "ProblemDetail";
    static final String VALIDATION_PROBLEM_DETAIL = "ValidationProblemDetail";
    static final String BEARER_AUTH = "bearerAuth";

    private static final String GENERIC_BAD_REQUEST = "Invalid request";
    private static final String PROBLEM_JSON = org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    @Bean
    OpenApiCustomizer apiDocumentCustomizer() {
        return openApi -> {
            openApi.setInfo(new Info().title("AREA API").version("v1").description("""
                API for AREA accounts, integrations and workflows.
                All application endpoints are available under `/api/v1`.
                Passwords and access tokens are never returned by account or error responses.
                """));
            openApi.setTags(List.of(
                    new Tag().name("System").description("API availability and OpenAPI specification."),
                    new Tag()
                            .name("Authentication")
                            .description("Local accounts, sessions and identity-provider sign-in."),
                    new Tag().name("Connections").description("OAuth authorization and connected services."),
                    new Tag().name("Catalog").description("Available workflow services and node capabilities."),
                    new Tag().name("Administration").description("Admin-only account, service and audit operations.")));
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            openApi.getComponents()
                    .addSchemas(PROBLEM_DETAIL, problemDetailSchema())
                    .addSchemas(VALIDATION_PROBLEM_DETAIL, validationProblemDetailSchema())
                    .addSecuritySchemes(
                            BEARER_AUTH,
                            new SecurityScheme()
                                    .type(SecurityScheme.Type.HTTP)
                                    .scheme("bearer")
                                    .bearerFormat("opaque")
                                    .description("Bearer token returned by `POST /api/v1/auth/login`."));
        };
    }

    @Bean
    OperationCustomizer problemDetailResponsesCustomizer() {
        return (operation, handlerMethod) -> {
            ApiResponses responses = operation.getResponses();
            Set<String> omitted = omittedDefaultStatuses(handlerMethod);
            BiConsumer<String, String> addDefault = (status, description) -> {
                if (!omitted.contains(status)) {
                    responses.putIfAbsent(status, new ApiResponse().description(description));
                }
            };
            if (acceptsInput(operation)) {
                addDefault.accept("400", GENERIC_BAD_REQUEST);
            }
            if (requiresBearerAuth(operation)) {
                addDefault.accept("401", "Missing, invalid, expired or revoked access token");
                addDefault.accept("403", "The account is disabled");
            }
            addDefault.accept("500", "Unexpected server error");

            Set<String> returnTypeStatuses = returnTypeSchemaStatuses(handlerMethod);
            responses.forEach((status, response) -> {
                if (isError(status) && !returnTypeStatuses.contains(status)) {
                    response.setContent(problemContent(Integer.parseInt(status), response.getDescription()));
                }
            });
            operation.setResponses(sortedByStatus(responses));
            return operation;
        };
    }

    private static boolean acceptsInput(Operation operation) {
        return operation.getRequestBody() != null
                || (operation.getParameters() != null
                        && operation.getParameters().stream().anyMatch(parameter -> !isAuthorizationHeader(parameter)));
    }

    /** A malformed Authorization header is reported as 401, not as a validation error. */
    private static boolean isAuthorizationHeader(Parameter parameter) {
        return "header".equals(parameter.getIn()) && HttpHeaders.AUTHORIZATION.equalsIgnoreCase(parameter.getName());
    }

    private static boolean requiresBearerAuth(Operation operation) {
        return operation.getSecurity() != null
                && operation.getSecurity().stream().anyMatch(requirement -> requirement.containsKey(BEARER_AUTH));
    }

    private static Set<String> returnTypeSchemaStatuses(HandlerMethod handlerMethod) {
        return AnnotatedElementUtils.findMergedRepeatableAnnotations(
                        handlerMethod.getMethod(),
                        io.swagger.v3.oas.annotations.responses.ApiResponse.class,
                        io.swagger.v3.oas.annotations.responses.ApiResponses.class)
                .stream()
                .filter(io.swagger.v3.oas.annotations.responses.ApiResponse::useReturnTypeSchema)
                .map(io.swagger.v3.oas.annotations.responses.ApiResponse::responseCode)
                .collect(Collectors.toSet());
    }

    private static Set<String> omittedDefaultStatuses(HandlerMethod handlerMethod) {
        OmitDefaultApiResponses omit = handlerMethod.getMethodAnnotation(OmitDefaultApiResponses.class);
        return omit == null ? Set.of() : Set.of(omit.value());
    }

    private static boolean isError(String status) {
        return status.length() == 3 && (status.startsWith("4") || status.startsWith("5"));
    }

    private static ApiResponses sortedByStatus(ApiResponses responses) {
        ApiResponses sorted = new ApiResponses();
        responses.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.naturalOrder()))
                .forEach(entry -> sorted.addApiResponse(entry.getKey(), entry.getValue()));
        sorted.setExtensions(responses.getExtensions());
        return sorted;
    }

    private static Content problemContent(int status, String description) {
        String schemaName = status == 400 ? VALIDATION_PROBLEM_DETAIL : PROBLEM_DETAIL;
        return new Content()
                .addMediaType(
                        PROBLEM_JSON,
                        new MediaType()
                                .schema(new Schema<>().$ref(ref(schemaName)))
                                .example(problemExample(status, description)));
    }

    /**
     * A sample built only from the response itself, so it matches its status instead of showing the schema's generic
     * 500 sample: the status code, its HTTP reason phrase as title and the response description as detail.
     */
    private static Map<String, Object> problemExample(int status, String description) {
        Map<String, Object> example = new LinkedHashMap<>();
        HttpStatus httpStatus = HttpStatus.resolve(status);
        if (httpStatus != null) {
            example.put("title", httpStatus.getReasonPhrase());
        }
        example.put("status", status);
        example.put("detail", description);
        return example;
    }

    private static Schema<?> problemDetailSchema() {
        return new ObjectSchema()
                .description("RFC 9457 problem details")
                .addProperty(
                        "type",
                        new StringSchema()
                                .description("URI identifying the problem type")
                                .format("uri")
                                .example("about:blank"))
                .addProperty(
                        "title",
                        new StringSchema()
                                .description("Short, human-readable summary")
                                .example("Internal server error"))
                .addProperty(
                        "status",
                        new IntegerSchema().description("HTTP status code").example(500))
                .addProperty(
                        "detail",
                        new StringSchema()
                                .description("Human-readable explanation specific to this occurrence")
                                .example("An unexpected error occurred"))
                .addProperty(
                        "instance",
                        new StringSchema()
                                .description("Request path that caused the problem")
                                .example("/api/v1/ping"))
                .required(List.of("type", "title", "status", "detail"));
    }

    private static Schema<?> validationProblemDetailSchema() {
        Schema<?> fieldError = new ObjectSchema()
                .addProperty(
                        "field",
                        new StringSchema().description("Invalid request field").example("username"))
                .addProperty(
                        "message",
                        new StringSchema()
                                .description("Validation constraint that was not satisfied")
                                .example("must not be blank"))
                .required(List.of("field", "message"));
        return new Schema<>()
                .description("Problem details for a rejected request; errors lists each invalid field when present")
                .allOf(List.of(
                        new Schema<>().$ref(ref(PROBLEM_DETAIL)),
                        new ObjectSchema()
                                .addProperty(
                                        "errors",
                                        new ArraySchema()
                                                .description("One entry per invalid request field")
                                                .items(fieldError))));
    }

    private static String ref(String schemaName) {
        return "#/components/schemas/" + schemaName;
    }
}
