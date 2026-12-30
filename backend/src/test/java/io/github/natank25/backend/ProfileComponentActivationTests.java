package io.github.natank25.backend;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.api.system.PingController;
import io.github.natank25.backend.common.AreaProperties;
import io.github.natank25.backend.execution.ExecutionRunner;
import io.github.natank25.backend.execution.JobQueue;
import io.github.natank25.backend.hooks.PolledTriggers;
import io.github.natank25.backend.hooks.TimerTriggers;
import io.github.natank25.backend.worker.ExecutionWorker;
import io.github.natank25.backend.worker.TriggerWorker;
import io.github.natank25.backend.worker.WorkerConfiguration;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ProfileComponentActivationTests {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(
                    PingController.class,
                    AreaProperties.class,
                    WorkerConfiguration.class,
                    ExecutionWorker.class,
                    TriggerWorker.class)
            .withBean(JobQueue.class, () -> Mockito.mock(JobQueue.class))
            .withBean(ExecutionRunner.class, () -> Mockito.mock(ExecutionRunner.class))
            .withBean(TimerTriggers.class, () -> Mockito.mock(TimerTriggers.class))
            .withBean(PolledTriggers.class, () -> Mockito.mock(PolledTriggers.class));

    @Test
    void apiProfileActivatesOnlyApiComponent() {
        contextRunner
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("api"))
                .run(context -> {
                    assertThat(context).hasSingleBean(PingController.class);
                    assertThat(context).doesNotHaveBean(WorkerConfiguration.class);
                    assertThat(context).doesNotHaveBean(ExecutionWorker.class);
                    assertThat(context).doesNotHaveBean(TriggerWorker.class);
                });
    }

    @Test
    void workerProfileActivatesOnlyWorkerComponent() {
        contextRunner
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("worker"))
                .run(context -> {
                    assertThat(context).doesNotHaveBean(PingController.class);
                    assertThat(context).hasSingleBean(WorkerConfiguration.class);
                    assertThat(context).hasSingleBean(ExecutionWorker.class);
                    assertThat(context).hasSingleBean(TriggerWorker.class);
                });
    }
}
