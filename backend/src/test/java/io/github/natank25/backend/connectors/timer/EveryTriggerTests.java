package io.github.natank25.backend.connectors.timer;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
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
    }
}
