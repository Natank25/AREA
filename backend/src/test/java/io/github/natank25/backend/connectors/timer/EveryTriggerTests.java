package io.github.natank25.backend.connectors.timer;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.common.LocalizedMessage;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EveryTriggerTests {

    private static final Instant PLANNED = Instant.parse("2026-01-01T00:00:00Z");

    private final EveryTrigger trigger = new EveryTrigger();

    @Test
    void nextRunIsOneIntervalAfterThePlannedRun() {
        assertThat(trigger.nextRun(Map.of("every", "PT1H"), PLANNED, PLANNED.plusSeconds(5)))
                .contains(Instant.parse("2026-01-01T01:00:00Z"));
    }

    @Test
    void missedRunsAreSkipped() {
        assertThat(trigger.nextRun(Map.of("every", "PT1H"), PLANNED, Instant.parse("2026-01-01T05:30:00Z")))
                .contains(Instant.parse("2026-01-01T06:00:00Z"));
    }

    @Test
    void missingOrInvalidIntervalGivesNoNextRun() {
        assertThat(trigger.nextRun(Map.of(), PLANNED, PLANNED)).isEmpty();
        assertThat(trigger.nextRun(Map.of("every", "hourly"), PLANNED, PLANNED)).isEmpty();
        assertThat(trigger.nextRun(Map.of("every", "PT0S"), PLANNED, PLANNED)).isEmpty();
        assertThat(trigger.nextRun(Map.of("every", "-PT1H"), PLANNED, PLANNED)).isEmpty();
    }

    @Test
    void intervalShorterThanTheMinimumGivesNoNextRun() {
        assertThat(trigger.nextRun(Map.of("every", "PT0.0005S"), PLANNED, PLANNED.plusSeconds(5)))
                .isEmpty();
        assertThat(trigger.nextRun(Map.of("every", "PT0.5S"), PLANNED, PLANNED.plusSeconds(5)))
                .isEmpty();
    }

    @Test
    void intervalAtTheMinimumIsAccepted() {
        assertThat(trigger.nextRun(Map.of("every", "PT1S"), PLANNED, PLANNED.plusMillis(2500)))
                .contains(PLANNED.plusSeconds(3));
    }

    @Test
    void intervalTooLargeToComputeGivesNoNextRun() {
        assertThat(trigger.nextRun(Map.of("every", "PT9223372036854775807S"), PLANNED, PLANNED))
                .isEmpty();
        assertThat(trigger.nextRun(Map.of("every", "PT1000000000000000H"), PLANNED, PLANNED))
                .isEmpty();
    }

    @Test
    void validateReportsTheProblemOfTheInterval() {
        assertThat(english(trigger.validate(Map.of()))).containsExactly("every is required");
        assertThat(english(trigger.validate(Map.of("every", "hourly"))))
                .containsExactly("every must be an ISO-8601 duration, such as PT1H");
        assertThat(english(trigger.validate(Map.of("every", "PT0.5S")))).containsExactly("every must be at least PT1S");
        assertThat(english(trigger.validate(Map.of("every", "-PT1H")))).containsExactly("every must be at least PT1S");
        assertThat(english(trigger.validate(Map.of("every", "PT1000000000000000H"))))
                .containsExactly("every is too long");
    }

    @Test
    void validateAcceptsAnIntervalOfAtLeastTheMinimum() {
        assertThat(english(trigger.validate(Map.of("every", "PT1S")))).isEmpty();
        assertThat(english(trigger.validate(Map.of("every", "P1D")))).isEmpty();
    }

    private static List<String> english(List<LocalizedMessage> messages) {
        return messages.stream().map(LocalizedMessage::english).toList();
    }
}
