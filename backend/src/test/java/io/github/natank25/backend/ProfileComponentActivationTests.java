package io.github.natank25.backend;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.api.system.PingController;
import io.github.natank25.backend.common.AreaProperties;
import io.github.natank25.backend.worker.WorkerScheduledPlaceholder;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ProfileComponentActivationTests {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(PingController.class, AreaProperties.class, WorkerScheduledPlaceholder.class);

    @Test
    void apiProfileActivatesOnlyApiComponent() {
        contextRunner
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("api"))
                .run(context -> {
                    assertThat(context).hasSingleBean(PingController.class);
                    assertThat(context).doesNotHaveBean(WorkerScheduledPlaceholder.class);
                });
    }

    @Test
    void workerProfileActivatesOnlyWorkerComponent() {
        contextRunner
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("worker"))
                .run(context -> {
                    assertThat(context).doesNotHaveBean(PingController.class);
                    assertThat(context).hasSingleBean(WorkerScheduledPlaceholder.class);
                });
    }
}
