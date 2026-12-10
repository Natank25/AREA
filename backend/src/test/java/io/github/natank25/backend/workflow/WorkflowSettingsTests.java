package io.github.natank25.backend.workflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WorkflowSettingsTests {

    private static final WorkflowSettings DEFAULTS = new WorkflowSettings(
            Duration.ofSeconds(30), Duration.ofMinutes(2), Duration.ofSeconds(30), 3, Duration.ofHours(1));

    @Test
    void missingFieldsUseTheDefaults() {
        WorkflowSettings settings =
                new WorkflowSettings(Duration.ofSeconds(5), null, null, 1, null).withDefaults(DEFAULTS);

        assertThat(settings)
                .isEqualTo(new WorkflowSettings(
                        Duration.ofSeconds(5), Duration.ofMinutes(2), Duration.ofSeconds(30), 1, Duration.ofHours(1)));
    }

    @Test
    void jsonRoundTripKeepsOnlyTheSetFields() {
        WorkflowSettings settings = new WorkflowSettings(null, Duration.ofMinutes(5), null, 2, Duration.ofDays(1));

        Map<String, Object> json = settings.toJson();

        assertThat(json)
                .containsOnly(
                        Map.entry("lease", "PT5M"),
                        Map.entry("maxAttempts", 2),
                        Map.entry("scheduleInterval", "PT24H"));
        assertThat(WorkflowSettings.fromJson(json)).isEqualTo(settings);
    }

    @Test
    void emptyJsonGivesEmptySettings() {
        assertThat(WorkflowSettings.fromJson(Map.of())).isEqualTo(WorkflowSettings.EMPTY);
        assertThat(WorkflowSettings.fromJson(null)).isEqualTo(WorkflowSettings.EMPTY);
    }

    @Test
    void malformedDurationIsRejected() {
        assertThatThrownBy(() -> WorkflowSettings.fromJson(Map.of("stepTimeout", "30 seconds")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("stepTimeout");
    }

    @Test
    void validateReportsEachInvalidField() {
        WorkflowSettings settings =
                new WorkflowSettings(Duration.ZERO, Duration.ofSeconds(-1), null, 0, Duration.ofMinutes(1));

        assertThat(settings.validate())
                .containsExactly(
                        "stepTimeout must be positive", "lease must be positive", "maxAttempts must be at least 1");
        assertThat(DEFAULTS.validate()).isEmpty();
    }
}
