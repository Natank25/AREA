package io.github.natank25.backend.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Locale;
import org.springdoc.webmvc.api.OpenApiWebMvcResource;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Profile("api")
public class OpenApiController {

    private final OpenApiWebMvcResource openApiResource;

    public OpenApiController(OpenApiWebMvcResource openApiResource) {
        this.openApiResource = openApiResource;
    }

    @GetMapping(value = "/openapi", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Read the API description and available operations")
    public byte[] openApi(HttpServletRequest request, Locale locale) throws tools.jackson.core.JacksonException {
        return openApiResource.openapiJson(request, request.getRequestURI(), locale);
    }
}
