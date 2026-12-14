package io.github.natank25.backend;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * One PostgreSQL container for every test context of the JVM.
 *
 * <p>The container is started here, not declared as a bean: a bean would be stopped by the first
 * context that closes (a {@code @DirtiesContext} test, for example), while contexts kept in the
 * test context cache still point at it. Testcontainers removes it when the JVM exits.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    public static final String APP_DB_PASSWORD = "test-app-password";

    private static final PostgreSQLContainer POSTGRES_CONTAINER =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));

    static {
        POSTGRES_CONTAINER.start();
    }

    @Bean
    DynamicPropertyRegistrar databaseRegistrar() {
        return registry -> {
            registry.add("spring.datasource.url", POSTGRES_CONTAINER::getJdbcUrl);
            registry.add("spring.datasource.username", POSTGRES_CONTAINER::getUsername);
            registry.add("spring.datasource.password", POSTGRES_CONTAINER::getPassword);
            registry.add("AREA_APP_DB_PASSWORD", () -> APP_DB_PASSWORD);
        };
    }
}
