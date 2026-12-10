package io.github.natank25.backend.common;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.workflow.WorkflowSettings;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.ConfigurationPropertiesAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class AreaPropertiesTests {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ConfigurationPropertiesAutoConfiguration.class))
            .withUserConfiguration(AreaProperties.class);

    @Test
    void defaultsWorkerPollIntervalAndConcurrency() {
        contextRunner.run(context -> {
            AreaProperties.Worker worker = context.getBean(AreaProperties.class).getWorker();
            assertThat(worker.getPollInterval()).isEqualTo(Duration.ofSeconds(1));
            assertThat(worker.getConcurrency()).isEqualTo(4);
        });
    }

    @Test
    void bindsWorkerSettingsFromAreaProperties() {
        contextRunner
                .withPropertyValues("area.worker.poll-interval=PT0.5S", "area.worker.concurrency=2")
                .run(context -> {
                    AreaProperties.Worker worker =
                            context.getBean(AreaProperties.class).getWorker();
                    assertThat(worker.getPollInterval()).isEqualTo(Duration.ofMillis(500));
                    assertThat(worker.getConcurrency()).isEqualTo(2);
                });
    }

    @Test
    void defaultsWorkflowSettings() {
        contextRunner.run(context -> assertThat(
                        context.getBean(AreaProperties.class).getWorkflow().toSettings())
                .isEqualTo(new WorkflowSettings(
                        Duration.ofSeconds(30),
                        Duration.ofMinutes(2),
                        Duration.ofSeconds(30),
                        3,
                        Duration.ofHours(1))));
    }

    @Test
    void bindsWorkflowSettingsFromAreaProperties() {
        contextRunner
                .withPropertyValues("area.workflow.step-timeout=PT5S", "area.workflow.max-attempts=5")
                .run(context -> {
                    AreaProperties.Workflow workflow =
                            context.getBean(AreaProperties.class).getWorkflow();
                    assertThat(workflow.getStepTimeout()).isEqualTo(Duration.ofSeconds(5));
                    assertThat(workflow.getMaxAttempts()).isEqualTo(5);
                });
    }
}
