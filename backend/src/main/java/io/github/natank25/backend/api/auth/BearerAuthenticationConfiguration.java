package io.github.natank25.backend.api.auth;

import java.util.List;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Registers the {@link CurrentUser} and {@link BearerToken} parameter resolvers. Their parameters are hidden from the
 * OpenAPI document, where endpoints declare the {@code bearerAuth} security requirement instead.
 */
@Configuration(proxyBeanMethods = false)
@Profile("api")
class BearerAuthenticationConfiguration implements WebMvcConfigurer {

    static {
        SpringDocUtils.getConfig().addAnnotationsToIgnore(CurrentUser.class, BearerToken.class);
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new BearerAuthenticationArgumentResolver());
    }
}
