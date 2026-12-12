package io.github.natank25.backend.api.config;

import io.github.natank25.backend.api.auth.OidcClientRegistrationRepository;
import io.github.natank25.backend.api.auth.OidcLoginFailureHandler;
import io.github.natank25.backend.api.auth.OidcLoginSuccessHandler;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.NullSecurityContextRepository;

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@Profile("api")
public class ApiSecurityConfiguration {

    private static final OAuth2AuthorizedClientRepository NO_AUTHORIZED_CLIENT_STORAGE =
            new OAuth2AuthorizedClientRepository() {
                @Override
                public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(
                        String clientRegistrationId, Authentication principal, HttpServletRequest request) {
                    return null;
                }

                @Override
                public void saveAuthorizedClient(
                        OAuth2AuthorizedClient authorizedClient,
                        Authentication principal,
                        HttpServletRequest request,
                        HttpServletResponse response) {}

                @Override
                public void removeAuthorizedClient(
                        String clientRegistrationId,
                        Authentication principal,
                        HttpServletRequest request,
                        HttpServletResponse response) {}
            };

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            ObjectProvider<OidcClientRegistrationRepository> clientRegistrations,
            ObjectProvider<OidcLoginSuccessHandler> successHandler,
            ObjectProvider<OidcLoginFailureHandler> failureHandler)
            throws Exception {
        // Temporary skeleton policy: replace with real authentication and authorization.
        http.csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll());
        if (clientRegistrations.getIfAvailable() != null) {
            http.oauth2Login(oauth2 -> oauth2.authorizedClientRepository(NO_AUTHORIZED_CLIENT_STORAGE)
                    .securityContextRepository(new NullSecurityContextRepository())
                    .redirectionEndpoint(endpoint -> endpoint.baseUri(ApiRoutes.OIDC_CALLBACK_PATTERN))
                    .successHandler(successHandler.getObject())
                    .failureHandler(failureHandler.getObject()));
        }
        return http.build();
    }
}
