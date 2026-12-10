package io.github.natank25.backend.workflow;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class WorkflowSettingsTests {

    @Test
    void validateReportsEachInvalidField() {
        WorkflowSettings settings =
                new WorkflowSettings(Duration.ZERO, Duration.ofSeconds(-1), null, 0, Duration.ofMinutes(1));

        assertThat(settings.validate())
                .containsExactly(
                        "stepTimeout must be positive", "lease must be positive", "maxAttempts must be at least 1");
    }

    @Test
    void defaultsAndPositiveValuesAreValid() {
        assertThat(WorkflowSettings.DEFAULTS.validate()).isEmpty();
        assertThat(new WorkflowSettings(
                                Duration.ofSeconds(1),
                                Duration.ofMinutes(1),
                                Duration.ofSeconds(1),
                                1,
                                Duration.ofDays(1))
                        .validate())
                .isEmpty();
    }
}
