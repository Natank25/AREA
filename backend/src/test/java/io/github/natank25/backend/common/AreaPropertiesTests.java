package io.github.natank25.backend.common;

import static org.assertj.core.api.Assertions.assertThat;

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
}
