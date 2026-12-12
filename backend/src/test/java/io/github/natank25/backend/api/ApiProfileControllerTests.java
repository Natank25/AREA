package io.github.natank25.backend.api;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.natank25.backend.api.config.ApiSecurityConfiguration;
import io.github.natank25.backend.api.system.HealthController;
import io.github.natank25.backend.api.system.PingController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.actuate.endpoint.SystemHealthDescriptor;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({HealthController.class, PingController.class})
@Import(ApiSecurityConfiguration.class)
@ActiveProfiles("api")
class ApiProfileControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HealthEndpoint healthEndpoint;

    @Test
    void pingReturnsOkWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/ping"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void healthReturnsAggregateStatusWithoutDetails() throws Exception {
        SystemHealthDescriptor health = mock(SystemHealthDescriptor.class);
        when(health.getStatus()).thenReturn(Status.UP);
        when(healthEndpoint.health()).thenReturn(health);

        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"status\":\"UP\"}"));
    }

    @Test
    void unhealthyHealthReturnsServiceUnavailableWithoutDetails() throws Exception {
        SystemHealthDescriptor health = mock(SystemHealthDescriptor.class);
        when(health.getStatus()).thenReturn(Status.DOWN);
        when(healthEndpoint.health()).thenReturn(health);

        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().json("{\"status\":\"DOWN\"}"));
    }

    @Test
    void unknownApiRouteNeedsAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/unknown")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    void unknownApiRouteReturnsNotFoundToASignedInUser() throws Exception {
        mockMvc.perform(get("/api/v1/unknown")).andExpect(status().isNotFound());
    }
}
