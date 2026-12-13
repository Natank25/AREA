package io.github.natank25.backend.api.config;

import io.github.natank25.backend.api.auth.BearerTokenAuthenticationFilter;
import io.github.natank25.backend.api.auth.OidcClientRegistrationRepository;
import io.github.natank25.backend.api.auth.OidcLoginFailureHandler;
import io.github.natank25.backend.api.auth.OidcLoginSuccessHandler;
import io.github.natank25.backend.auth.AuthService;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.web.servlet.HandlerExceptionResolver;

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

    /**
     * Every route requires a valid Bearer token, except the ones listed here: a new route is protected unless it is
     * added to this list.
     */
    @Bean
    SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            ObjectProvider<AuthService> authService,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver,
            ObjectProvider<OidcClientRegistrationRepository> clientRegistrations,
            ObjectProvider<OidcLoginSuccessHandler> successHandler,
            ObjectProvider<OidcLoginFailureHandler> failureHandler)
            throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .addFilterBefore(new BearerTokenAuthenticationFilter(authService), AuthorizationFilter.class)
                .authorizeHttpRequests(authorize -> authorize
                        // The error page of a request that was already let through, such as a 404 for a signed-in user.
                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.GET,
                                ApiRoutes.V1 + "/ping",
                                ApiRoutes.V1 + "/health",
                                ApiRoutes.V1 + "/openapi",
                                ApiRoutes.V1 + "/catalog",
                                ApiRoutes.V1 + "/oidc/providers",
                                ApiRoutes.OIDC + "/*/login",
                                ApiRoutes.OIDC_CALLBACK_PATTERN,
                                // The provider sends the browser back here, without a Bearer token.
                                ApiRoutes.V1 + "/connections/*/callback",
                                "/oauth2/authorization/*")
                        .permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                ApiRoutes.V1 + "/auth/register",
                                ApiRoutes.V1 + "/auth/login",
                                ApiRoutes.OIDC + "/exchange")
                        .permitAll()
                        // OpenAPI document and Swagger UI.
                        .requestMatchers(HttpMethod.GET, "/api/openapi.json/**", "/api/docs/**", "/api/swagger-ui/**")
                        .permitAll()
                        // Health probes, on the management port.
                        .requestMatchers(HttpMethod.GET, "/actuator/health/**")
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(
                        (request, response, exception) -> exceptionResolver.resolveException(
                                request, response, null, BearerTokenAuthenticationFilter.rejection(request))));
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
