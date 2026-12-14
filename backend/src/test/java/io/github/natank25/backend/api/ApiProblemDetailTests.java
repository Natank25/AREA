package io.github.natank25.backend.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.natank25.backend.api.config.ApiProblemDetailAdvice;
import io.github.natank25.backend.api.config.ApiSecurityConfiguration;
import io.github.natank25.backend.api.system.PingController;
import io.github.natank25.backendfixtures.UnexpectedExceptionTestController;
import io.github.natank25.backendfixtures.ValidationTestController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PingController.class)
@Import({
    ApiSecurityConfiguration.class,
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
}
