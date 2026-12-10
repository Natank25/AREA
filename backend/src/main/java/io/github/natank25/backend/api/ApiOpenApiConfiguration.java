package io.github.natank25.backend.api;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import java.util.List;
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
            if (openApi.getComponents() == null) {
                openApi.setComponents(new Components());
            }
            openApi.getComponents()
                    .addSchemas(PROBLEM_DETAIL, problemDetailSchema())
                    .addSchemas(VALIDATION_PROBLEM_DETAIL, validationProblemDetailSchema());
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
        return new ApiResponse()
                .description(description)
                .content(new Content()
                        .addMediaType(PROBLEM_JSON, new MediaType().schema(new Schema<>().$ref(ref(schemaName)))));
    }

    private static Schema<?> problemDetailSchema() {
        return new ObjectSchema()
                .description("RFC 9457 problem details")
                .addProperty("type", new StringSchema().format("uri").example("about:blank"))
                .addProperty("title", new StringSchema().example("Internal server error"))
                .addProperty("status", new IntegerSchema().example(500))
                .addProperty("detail", new StringSchema().example("An unexpected error occurred"))
                .addProperty("instance", new StringSchema().format("uri").example("/api/v1/ping"));
    }

    private static Schema<?> validationProblemDetailSchema() {
        Schema<?> fieldError = new ObjectSchema()
                .addProperty("field", new StringSchema().example("name"))
                .addProperty("message", new StringSchema().example("must not be blank"))
                .required(List.of("field", "message"));
        return new Schema<>()
                .description("Problem details for a rejected request; errors lists each invalid field when present")
                .allOf(List.of(
                        new Schema<>().$ref(ref(PROBLEM_DETAIL)),
                        new ObjectSchema().addProperty("errors", new ArraySchema().items(fieldError))));
    }

    private static String ref(String schemaName) {
        return "#/components/schemas/" + schemaName;
    }
}
