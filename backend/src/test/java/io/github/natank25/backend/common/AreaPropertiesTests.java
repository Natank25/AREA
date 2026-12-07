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
    void defaultsWorkerLogIntervalToOneMinute() {
        contextRunner.run(context -> assertThat(
                        context.getBean(AreaProperties.class).getWorker().getLogInterval())
                .isEqualTo(Duration.ofMinutes(1)));
    }

    @Test
    void bindsWorkerLogIntervalFromAreaProperties() {
        contextRunner
                .withPropertyValues("area.worker.log-interval=PT45S")
                .run(context -> assertThat(context.getBean(AreaProperties.class)
                                .getWorker()
                                .getLogInterval())
                        .isEqualTo(Duration.ofSeconds(45)));
    }
}
