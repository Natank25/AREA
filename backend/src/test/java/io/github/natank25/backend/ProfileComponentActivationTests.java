package io.github.natank25.backend;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.api.PingController;
import io.github.natank25.backend.common.AreaProperties;
import io.github.natank25.backend.execution.ExecutionRunner;
import io.github.natank25.backend.execution.JobQueue;
import io.github.natank25.backend.hooks.ScheduleTick;
import io.github.natank25.backend.worker.JobWorker;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ProfileComponentActivationTests {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(PingController.class, AreaProperties.class, JobWorker.class)
            .withBean(JobQueue.class, () -> Mockito.mock(JobQueue.class))
            .withBean(ExecutionRunner.class, () -> Mockito.mock(ExecutionRunner.class))
            .withBean(ScheduleTick.class, () -> Mockito.mock(ScheduleTick.class));

    @Test
    void apiProfileActivatesOnlyApiComponent() {
        contextRunner
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("api"))
                .run(context -> {
                    assertThat(context).hasSingleBean(PingController.class);
                    assertThat(context).doesNotHaveBean(JobWorker.class);
                });
    }

    @Test
    void workerProfileActivatesOnlyWorkerComponent() {
        contextRunner
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("worker"))
                .run(context -> {
                    assertThat(context).doesNotHaveBean(PingController.class);
                    assertThat(context).hasSingleBean(JobWorker.class);
                });
    }
}
