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
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Documents the RFC 9457 error responses produced by {@link ApiProblemDetailAdvice}. */
@Configuration(proxyBeanMethods = false)
@Profile("api")
class ApiOpenApiConfiguration {

    static final String PROBLEM_DETAIL = "ProblemDetail";
    static final String VALIDATION_PROBLEM_DETAIL = "ValidationProblemDetail";

    private static final String PROBLEM_JSON = org.springframework.http.MediaType.APPLICATION_PROBLEM_JSON_VALUE;

    @Bean
    OpenApiCustomizer problemDetailResponsesCustomizer() {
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
                            "bearerAuth",
                            new SecurityScheme()
                                    .type(SecurityScheme.Type.HTTP)
                                    .scheme("bearer")
                                    .bearerFormat("opaque")
                                    .description("Bearer token returned by `POST /api/v1/auth/login`."));
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths()
                    .values()
                    .forEach(path -> path.readOperations().forEach(operation -> {
                        if (acceptsInput(operation)) {
                            operation
                                    .getResponses()
                                    .putIfAbsent("400", problemResponse("Invalid request", VALIDATION_PROBLEM_DETAIL));
                        }
                        operation
                                .getResponses()
                                .putIfAbsent("500", problemResponse("Unexpected server error", PROBLEM_DETAIL));
                    }));
        };
    }

    private static boolean acceptsInput(Operation operation) {
        return operation.getRequestBody() != null
                || (operation.getParameters() != null
                        && !operation.getParameters().isEmpty());
    }

    private static ApiResponse problemResponse(String description, String schemaName) {
        int status = VALIDATION_PROBLEM_DETAIL.equals(schemaName) ? 400 : 500;
        String title = status == 400 ? "Validation failed" : "Internal server error";
        String detail = status == 400 ? "Request validation failed" : "An unexpected error occurred";
        Object example = status == 400
                ? Map.of(
                        "type",
                        "about:blank",
                        "title",
                        title,
                        "status",
                        status,
                        "detail",
                        detail,
                        "errors",
                        List.of(Map.of("field", "username", "message", "must not be blank")))
                : Map.of("type", "about:blank", "title", title, "status", status, "detail", detail);
        return new ApiResponse()
                .description(description)
                .content(new Content()
                        .addMediaType(
                                PROBLEM_JSON,
                                new MediaType()
                                        .schema(new Schema<>().$ref(ref(schemaName)))
                                        .example(example)));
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
