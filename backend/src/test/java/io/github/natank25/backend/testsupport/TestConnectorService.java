package io.github.natank25.backend.testsupport;

import io.github.natank25.backend.connectors.ConnectorService;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Declares the {@code test} service, so the catalog accepts the {@code test.*} runners of the tests. It
 * has no {@code catalog.services} row, so its capabilities never appear in {@code GET /catalog}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestConnectorService {

    public static final String KEY = "test";

    @Bean
    ConnectorService testService() {
        return new ConnectorService() {
            @Override
            public String key() {
                return KEY;
            }

            @Override
            public String name() {
                return "Test";
            }

            @Override
            public String description() {
                return "Runners used by the tests.";
            }
        };
    }
}
