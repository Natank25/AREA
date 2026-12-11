package io.github.natank25.backend.api.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@ConfigurationProperties(prefix = "area.auth.oidc")
@Validated
public class OidcProvidersProperties {

    @Valid
    private Map<String, Provider> providers = new LinkedHashMap<>();

    public Map<String, Provider> getProviders() {
        return providers;
    }

    public void setProviders(Map<String, Provider> providers) {
        this.providers = providers;
    }

    public static class Provider {

        @NotBlank
        private String name;

        private String issuerUri;

        private String clientId;

        private String clientSecret;

        private List<String> scopes = new ArrayList<>(List.of("openid", "profile", "email"));

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getIssuerUri() {
            return issuerUri;
        }

        public void setIssuerUri(String issuerUri) {
            this.issuerUri = issuerUri;
        }

        public String getClientId() {
            return clientId;
        }

        public void setClientId(String clientId) {
            this.clientId = clientId;
        }

        public String getClientSecret() {
            return clientSecret;
        }

        public void setClientSecret(String clientSecret) {
            this.clientSecret = clientSecret;
        }

        public List<String> getScopes() {
            return scopes;
        }

        public void setScopes(List<String> scopes) {
            this.scopes = scopes;
        }

        public boolean isConfigured() {
            return hasText(issuerUri) && hasText(clientId) && hasText(clientSecret);
        }

        @AssertTrue(message = "OIDC issuer URI, client ID and client secret must be configured together")
        public boolean isOidcConfigurationComplete() {
            int configuredValues =
                    (hasText(issuerUri) ? 1 : 0) + (hasText(clientId) ? 1 : 0) + (hasText(clientSecret) ? 1 : 0);
            return configuredValues == 0 || configuredValues == 3;
        }

        private static boolean hasText(String value) {
            return value != null && !value.isBlank();
        }
    }
}
