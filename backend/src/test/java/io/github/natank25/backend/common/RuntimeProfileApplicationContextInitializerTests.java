package io.github.natank25.backend.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.support.SpringFactoriesLoader;

class RuntimeProfileApplicationContextInitializerTests {

    @Test
    void registersApplicationContextInitializer() {
        assertThat(SpringFactoriesLoader.forDefaultResourceLocation(getClass().getClassLoader())
                        .load(
                                ApplicationContextInitializer.class,
                                SpringFactoriesLoader.ArgumentResolver.none(),
                                SpringFactoriesLoader.FailureHandler.throwing()))
                .anyMatch(RuntimeProfileApplicationContextInitializer.class::isInstance);
    }

    @Test
    void addsInitializerToSpringApplication() {
        SpringApplication application = new SpringApplication(ProfileProbeConfiguration.class);

        assertThat(application.getInitializers())
                .anyMatch(RuntimeProfileApplicationContextInitializer.class::isInstance);
    }

    @Test
    void defaultsToApiWhenNoProfileIsActive() {
        assertRuntimeProfile("api");
    }

    @Test
    void acceptsExplicitApiProfile() {
        assertRuntimeProfile("api", "api");
    }

    @Test
    void acceptsExplicitWorkerProfile() {
        assertRuntimeProfile("worker", "worker");
    }

    @Test
    void acceptsCustomProfileAlongsideRuntimeProfile() {
        assertRuntimeProfile("api", "test", "api");
    }

    @Test
    void rejectsCustomProfileWithoutRuntimeProfile() {
        assertThatThrownBy(() -> start("test"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Exactly one runtime profile");
    }

    @Test
    void rejectsBothRuntimeProfiles() {
        assertThatThrownBy(() -> start("api", "worker"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Exactly one runtime profile");
    }

    private void assertRuntimeProfile(String expected, String... profiles) {
        try (ConfigurableApplicationContext context = start(profiles)) {
            assertThat(context.getEnvironment().acceptsProfiles(Profiles.of(expected)))
                    .isTrue();
            String otherProfile = expected.equals("api") ? "worker" : "api";
            assertThat(context.getEnvironment().acceptsProfiles(Profiles.of(otherProfile)))
                    .isFalse();
        }
    }

    private ConfigurableApplicationContext start(String... profiles) {
        SpringApplicationBuilder builder = new SpringApplicationBuilder(ProfileProbeConfiguration.class)
                .web(WebApplicationType.NONE)
                .properties("spring.main.banner-mode=off", "spring.main.log-startup-info=false");
        String[] arguments = profiles.length == 0
                ? new String[0]
                : new String[] {"--spring.profiles.active=" + String.join(",", profiles)};
        return builder.run(arguments);
    }

    @Configuration(proxyBeanMethods = false)
    static class ProfileProbeConfiguration {}
}
