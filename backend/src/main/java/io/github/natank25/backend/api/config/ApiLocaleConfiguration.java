package io.github.natank25.backend.api.config;

import java.util.List;
import java.util.Locale;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

/**
 * The language of the API's messages: the first language of the request's {@code Accept-Language} header that the
 * server has, French or English. English when the header is missing or names no language the server has.
 */
@Configuration(proxyBeanMethods = false)
@Profile("api")
public class ApiLocaleConfiguration {

    /** The languages of the message files. The first one is the default. */
    public static final List<Locale> SUPPORTED_LOCALES = List.of(Locale.ENGLISH, Locale.FRENCH);

    // The DispatcherServlet looks the resolver up by this name, and Spring Boot then does not define its own.
    @Bean(DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
    public LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        resolver.setSupportedLocales(SUPPORTED_LOCALES);
        resolver.setDefaultLocale(SUPPORTED_LOCALES.getFirst());
        return resolver;
    }
}
