package io.github.natank25.backend.api;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.natank25.backend.api.catalog.CatalogController;
import io.github.natank25.backend.api.config.ApiSecurityConfiguration;
import io.github.natank25.backend.catalog.CatalogDefinitionRegistry;
import io.github.natank25.backend.catalog.CatalogService;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CatalogController.class)
@Import({ApiSecurityConfiguration.class, CatalogDefinitionRegistry.class})
@ActiveProfiles("api")
class CatalogControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogServiceRepository catalogServiceRepository;

    @Test
    void catalogListsAvailableServicesAndModularCapabilitiesWithoutAuthentication() throws Exception {
        CatalogService timer = new CatalogService("timer", false);
        CatalogService area = new CatalogService("area", false);
        CatalogService google = new CatalogService("google", true);
        CatalogService disabled = new CatalogService("disabled", false);
        disabled.setDisabledAt(Instant.now());
        when(catalogServiceRepository.findAllByDisabledAtIsNullOrderByKeyAsc())
                .thenReturn(List.of(timer, area, google, disabled));

        mockMvc.perform(get("/api/v1/catalog"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.services.length()").value(3))
                .andExpect(jsonPath("$.services[?(@.key == 'timer')].triggers[0].key")
                        .value("timer.scheduled"))
                .andExpect(jsonPath("$.services[?(@.key == 'area')].reactions[0].parameters[0].key")
                        .value("message"))
                .andExpect(jsonPath("$.services[?(@.key == 'google')].requiresOauth")
                        .value(true))
                .andExpect(jsonPath("$.services[?(@.key == 'google')].triggers[0].parameters[0].key")
                        .value("from"))
                .andExpect(jsonPath("$.conditions[0].key").value("condition.compare"))
                .andExpect(jsonPath("$.loops").isArray())
                .andExpect(
                        content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("disabled"))));
    }
}
