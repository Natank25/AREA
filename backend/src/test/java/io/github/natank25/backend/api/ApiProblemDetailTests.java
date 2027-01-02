package io.github.natank25.backend.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.natank25.backend.api.config.ApiLocaleConfiguration;
import io.github.natank25.backend.api.config.ApiProblemDetailAdvice;
import io.github.natank25.backend.api.config.ApiSecurityConfiguration;
import io.github.natank25.backend.api.system.PingController;
import io.github.natank25.backendfixtures.UnexpectedExceptionTestController;
import io.github.natank25.backendfixtures.ValidationTestController;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PingController.class)
@Import({
    ApiSecurityConfiguration.class,
    ApiLocaleConfiguration.class,
    ApiProblemDetailAdvice.class,
    ValidationTestController.class,
    UnexpectedExceptionTestController.class
})
@ActiveProfiles("api")
@ExtendWith(OutputCaptureExtension.class)
@WithMockUser
class ApiProblemDetailTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void unknownRouteReturnsProblemDetail() throws Exception {
        mockMvc.perform(get("/api/v1/unknown"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void validationFailureIncludesErrorsArray() throws Exception {
        mockMvc.perform(post("/test-validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].message").isNotEmpty());
    }

    @Test
    void unexpectedFailureIsLoggedAndSanitized(CapturedOutput output) throws Exception {
        var response = mockMvc.perform(get("/test-error"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred"))
                .andReturn()
                .getResponse();

        assertThat(response.getContentAsString())
                .doesNotContain("sensitive database credential")
                .doesNotContain("stackTrace");
        assertThat(output.getOut() + output.getErr()).contains("sensitive database credential");
    }

    @Test
    void unknownRouteIsInFrenchWhenTheClientAsksForFrench() throws Exception {
        mockMvc.perform(get("/api/v1/unknown").header(HttpHeaders.ACCEPT_LANGUAGE, "fr-FR,fr;q=0.9,en;q=0.8"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Introuvable"))
                .andExpect(jsonPath("$.detail").value("La ressource api/v1/unknown est introuvable."));
    }

    @Test
    void validationFailureIsInFrenchWhenTheClientAsksForFrench() throws Exception {
        mockMvc.perform(post("/test-validation")
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "fr")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Échec de la validation"))
                .andExpect(jsonPath("$.detail").value("La validation de la requête a échoué"))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].message").value("ne doit pas être vide"));
    }

    @Test
    void unexpectedFailureIsInFrenchWhenTheClientAsksForFrench() throws Exception {
        mockMvc.perform(get("/test-error").header(HttpHeaders.ACCEPT_LANGUAGE, "fr"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Erreur interne du serveur"))
                .andExpect(jsonPath("$.detail").value("Une erreur inattendue s'est produite"));
    }

    // The server's own language is French here, so these also check that it is never used in its place.
    @ParameterizedTest
    @ValueSource(strings = {"", "de", "de-DE,es;q=0.8"})
    void errorsAreInEnglishWithoutALanguageTheServerHas(String acceptLanguage) throws Exception {
        Locale serverLocale = Locale.getDefault();
        Locale.setDefault(Locale.FRENCH);
        try {
            var request = post("/test-validation")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"\"}");
            if (!acceptLanguage.isEmpty()) {
                request.header(HttpHeaders.ACCEPT_LANGUAGE, acceptLanguage);
            }
            mockMvc.perform(request)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.title").value("Validation failed"))
                    .andExpect(jsonPath("$.detail").value("Request validation failed"))
                    .andExpect(jsonPath("$.errors[0].message").value("must not be blank"));
        } finally {
            Locale.setDefault(serverLocale);
        }
    }

    // The security filters reject the request before the DispatcherServlet resolves its language.
    @Test
    @WithAnonymousUser
    void missingTokenIsInFrenchWhenTheClientAsksForFrench() throws Exception {
        mockMvc.perform(get("/api/v1/unknown").header(HttpHeaders.ACCEPT_LANGUAGE, "fr"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Non authentifié"))
                .andExpect(jsonPath("$.detail").value("Un jeton Bearer valide est requis"));
    }

    @Test
    @WithAnonymousUser
    void missingTokenIsInEnglishByDefault() throws Exception {
        mockMvc.perform(get("/api/v1/unknown"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Unauthorized"))
                .andExpect(jsonPath("$.detail").value("A valid Bearer token is required"));
    }
}
