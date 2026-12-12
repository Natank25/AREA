package io.github.natank25.backend.api.auth;

import io.github.natank25.backend.api.config.ApiRoutes;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrations;

@Configuration(proxyBeanMethods = false)
@Profile("api")
class OidcClientConfiguration {

    @Bean
    OidcClientRegistrationRepository clientRegistrationRepository(OidcProvidersProperties properties) {
        Map<String, ClientRegistration> registrations = new LinkedHashMap<>();
        properties.getProviders().forEach((registrationId, provider) -> {
            if (provider.isConfigured()) {
                if (!registrationId.matches("[a-z][a-z0-9_-]{0,63}")) {
                    throw new IllegalStateException("Invalid OIDC provider identifier: " + registrationId);
                }
                if (!provider.getScopes().contains("openid")) {
                    throw new IllegalStateException(
                            "OIDC provider " + registrationId + " must request the openid scope");
                }
                ClientRegistration registration = ClientRegistrations.fromIssuerLocation(provider.getIssuerUri())
                        .registrationId(registrationId)
                        .clientId(provider.getClientId())
                        .clientSecret(provider.getClientSecret())
                        .clientName(provider.getName())
                        .scope(provider.getScopes().toArray(String[]::new))
                        .redirectUri(ApiRoutes.OIDC_CALLBACK_REDIRECT_URI_TEMPLATE)
                        .build();
                registrations.put(registrationId, registration);
            }
        });
        return new OidcClientRegistrationRepository(registrations);
    }
}
