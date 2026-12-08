package io.github.natank25.backend.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PingController.class)
@Import(ApiSecurityConfiguration.class)
@ActiveProfiles("api")
class ApiProfileControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void pingReturnsOkWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/ping"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void unknownApiRouteReturnsNotFoundWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/unknown")).andExpect(status().isNotFound());
    }
}
