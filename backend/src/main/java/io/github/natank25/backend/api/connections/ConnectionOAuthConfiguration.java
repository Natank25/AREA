package io.github.natank25.backend.api.connections;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@Profile("api")
class ConnectionOAuthConfiguration {

    @Bean
    RestClient.Builder connectionOAuthRestClientBuilder() {
        return RestClient.builder();
    }
}
