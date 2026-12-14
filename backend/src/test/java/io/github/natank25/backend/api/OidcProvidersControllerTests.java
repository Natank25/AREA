package io.github.natank25.backend.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.natank25.backend.api.auth.OidcProvidersController;
import io.github.natank25.backend.api.auth.OidcProvidersProperties;
import io.github.natank25.backend.api.config.ApiSecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        value = OidcProvidersController.class,
        properties = {
            "area.auth.oidc.providers.google.name=Google",
            "area.auth.oidc.providers.google.issuer-uri=https://accounts.google.com",
            "area.auth.oidc.providers.google.client-id=google-test-client",
            "area.auth.oidc.providers.google.client-secret=google-test-secret",
            "area.auth.oidc.providers.example.name=Example Identity",
            "area.auth.oidc.providers.example.issuer-uri=https://identity.example.test",
            "area.auth.oidc.providers.example.client-id=example-test-client",
            "area.auth.oidc.providers.example.client-secret=example-test-secret"
        })
@Import({ApiSecurityConfiguration.class, OidcProvidersProperties.class})
@ActiveProfiles("api")
class OidcProvidersControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void listsConfiguredProvidersPubliclyWithoutCredentials() throws Exception {
        mockMvc.perform(get("/api/v1/oidc/providers"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.providers.length()").value(2))
                .andExpect(jsonPath("$.providers[0].key").value("example"))
                .andExpect(jsonPath("$.providers[0].name").value("Example Identity"))
                .andExpect(jsonPath("$.providers[1].key").value("google"))
                .andExpect(content()
                        .string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("client-secret"))));
    }
}
