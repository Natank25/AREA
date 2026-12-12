package io.github.natank25.backend.api.system;

import io.github.natank25.backend.api.config.ApiRoutes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Locale;
import org.springdoc.webmvc.api.OpenApiWebMvcResource;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiRoutes.V1)
@Profile("api")
public class OpenApiController {

    private final OpenApiWebMvcResource openApiResource;

    public OpenApiController(OpenApiWebMvcResource openApiResource) {
        this.openApiResource = openApiResource;
    }

    @GetMapping(value = "/openapi", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Download the OpenAPI specification", description = """
        Returns the generated OpenAPI 3 description for this API as JSON.
        The interactive Swagger UI is available at `/api/docs`.
        """, tags = "System")
    @ApiResponse(
            responseCode = "200",
            description = "OpenAPI specification document",
            content =
                    @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(type = "object", description = "OpenAPI 3 specification")))
    public byte[] openApi(HttpServletRequest request, Locale locale) throws tools.jackson.core.JacksonException {
        return openApiResource.openapiJson(request, request.getRequestURI(), locale);
    }
}
