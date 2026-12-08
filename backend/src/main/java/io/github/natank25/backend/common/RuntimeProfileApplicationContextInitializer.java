package io.github.natank25.backend.common;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

public class RuntimeProfileApplicationContextInitializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        Set<String> configuredProfiles = new LinkedHashSet<>(
                Arrays.asList(applicationContext.getEnvironment().getActiveProfiles()));
        if (configuredProfiles.isEmpty()) {
            configuredProfiles.addAll(
                    Arrays.asList(applicationContext.getEnvironment().getDefaultProfiles()));
        }
        List<String> runtimeProfiles = configuredProfiles.stream()
                .filter(profile -> profile.equals("api") || profile.equals("worker"))
                .toList();

        if (runtimeProfiles.size() != 1) {
            throw new IllegalStateException("Exactly one runtime profile ('api' or 'worker') must be active; found "
                    + (runtimeProfiles.isEmpty() ? "none" : runtimeProfiles));
        }
    }
}
