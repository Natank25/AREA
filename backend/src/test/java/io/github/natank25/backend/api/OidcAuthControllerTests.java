package io.github.natank25.backend.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.natank25.backend.api.auth.OidcAuthController;
import io.github.natank25.backend.api.config.ApiProblemDetailAdvice;
import io.github.natank25.backend.api.config.ApiRoutes;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OidcAuthController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({ApiProblemDetailAdvice.class, OidcAuthControllerTests.RegistrationConfiguration.class})
@ActiveProfiles("api")
class OidcAuthControllerTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void configuredProviderLoginRedirectsToSpringAuthorizationFlow() throws Exception {
        mockMvc.perform(get("/api/v1/auth/oidc/google/login"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "/oauth2/authorization/google"));
    }

    @Test
    void unconfiguredProviderIsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/auth/oidc/unknown/login")).andExpect(status().isNotFound());
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RegistrationConfiguration {

        @Bean
        ClientRegistrationRepository clientRegistrationRepository() {
            ClientRegistration google = ClientRegistration.withRegistrationId("google")
                    .clientId("test-client")
                    .clientSecret("test-secret")
                    .clientName("Google")
                    .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                    .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                    .redirectUri(ApiRoutes.OIDC_CALLBACK_REDIRECT_URI_TEMPLATE)
                    .authorizationUri("https://identity.example.test/authorize")
                    .tokenUri("https://identity.example.test/token")
                    .userInfoUri("https://identity.example.test/userinfo")
                    .userNameAttributeName("sub")
                    .scope("openid", "profile")
                    .build();
            return registrationId -> Map.of("google", google).get(registrationId);
        }
    }
}
