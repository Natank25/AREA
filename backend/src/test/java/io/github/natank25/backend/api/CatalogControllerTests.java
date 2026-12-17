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
import io.github.natank25.backend.connectors.area.AreaService;
import io.github.natank25.backend.connectors.area.ContainsCondition;
import io.github.natank25.backend.connectors.area.ManualAction;
import io.github.natank25.backend.connectors.area.NotifyReaction;
import io.github.natank25.backend.connectors.google.GoogleService;
import io.github.natank25.backend.connectors.timer.EveryTrigger;
import io.github.natank25.backend.connectors.timer.TimerService;
import io.github.natank25.backend.notification.NotificationService;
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
@Import({
    ApiSecurityConfiguration.class,
    CatalogDefinitionRegistry.class,
    AreaService.class,
    GoogleService.class,
    TimerService.class,
    ManualAction.class,
    EveryTrigger.class,
    NotifyReaction.class,
    ContainsCondition.class
})
@ActiveProfiles("api")
class CatalogControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogServiceRepository catalogServiceRepository;

    @MockitoBean
    private NotificationService notificationService;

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
                .andExpect(jsonPath("$.services[?(@.key == 'timer')].actions[0].key")
                        .value("timer.every"))
                .andExpect(jsonPath("$.services[?(@.key == 'timer')].actions[0].category")
                        .value("timer"))
                .andExpect(jsonPath("$.services[?(@.key == 'timer')].actions[0].type")
                        .value("trigger"))
                .andExpect(jsonPath("$.services[?(@.key == 'timer')].actions[0].tags[0]")
                        .value("time"))
                .andExpect(jsonPath("$.services[?(@.key == 'area')].actions[0].key")
                        .value("area.manual"))
                .andExpect(jsonPath("$.services[?(@.key == 'area')].actions[0].type")
                        .value("trigger"))
                .andExpect(jsonPath("$.services[?(@.key == 'area')].actions[0].dynamicOutputs")
                        .value(true))
                .andExpect(jsonPath("$.services[?(@.key == 'area')].reactions[0].key")
                        .value("area.notify"))
                .andExpect(jsonPath("$.services[?(@.key == 'area')].reactions[0].type")
                        .value("action"))
                .andExpect(jsonPath("$.services[?(@.key == 'area')].reactions[0].tags[0]")
                        .value("notification"))
                .andExpect(jsonPath("$.services[?(@.key == 'area')].reactions[0].parameters[0].key")
                        .value("title"))
                .andExpect(jsonPath("$.services[?(@.key == 'area')].reactions[0].outputs[0].key")
                        .value("notificationId"))
                .andExpect(jsonPath("$.services[?(@.key == 'google')].requiresOauth")
                        .value(true))
                .andExpect(jsonPath("$.services[?(@.key == 'timer')].actions[0].parameters[0].key")
                        .value("every"))
                .andExpect(jsonPath("$.services[?(@.key == 'timer')].actions[0].outputs[1].key")
                        .value("firedAt"))
                .andExpect(jsonPath("$.conditions[0].key").value("area.contains"))
                .andExpect(jsonPath("$.conditions[0].type").value("condition"))
                .andExpect(jsonPath("$.conditions[0].category").value("area"))
                .andExpect(jsonPath("$.conditions[0].outputs[0].key").value("result"))
                .andExpect(jsonPath("$.loops").isArray())
                .andExpect(
                        content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("disabled"))));
    }
}
