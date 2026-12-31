package io.github.natank25.backend.connectors.timer;

import io.github.natank25.backend.common.LocalizedMessage;
import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.ParameterDefinition;
import io.github.natank25.backend.connectors.ScheduledTrigger;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Fires at a fixed interval, given as an ISO-8601 duration: {@code {"every": "PT1H"}}. The interval
 * must be at least {@link #MIN_INTERVAL} and short enough to count in milliseconds. A config saved
 * before these rules, or a next run that cannot be computed, gives no next run, so the schedule stops
 * instead of failing on every pass. Output: {@code scheduledAt}, the planned time, and {@code firedAt},
 * when the worker fired it.
 */
@Component
public class EveryTrigger implements ScheduledTrigger {

    public static final String TYPE_KEY = "timer.every";

    /** The worker checks for due triggers about once a second, so a shorter interval cannot be met. */
    public static final Duration MIN_INTERVAL = Duration.ofSeconds(1);

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Interval elapsed",
                "Starts the workflow every time the configured interval elapses.",
                List.of(ParameterDefinition.required(
                        "every", "Interval", "string", "ISO-8601 duration of at least one second, such as PT1H.")),
                List.of(
                        new OutputDefinition(
                                "scheduledAt",
                                "Scheduled at",
                                "string",
                                "When the run was planned, as an ISO-8601 instant."),
                        new OutputDefinition(
                                "firedAt", "Fired at", "string", "When the run started, as an ISO-8601 instant.")),
                List.of("time", "schedule"));
    }

    @Override
    public List<LocalizedMessage> validate(Map<String, Object> config) {
        Object every = config.get("every");
        if (every == null) {
            return List.of(LocalizedMessage.of("error.timer.everyRequired", "every is required"));
        }
        Duration interval;
        try {
            interval = Duration.parse(every.toString());
        } catch (DateTimeParseException e) {
            return List.of(
                    LocalizedMessage.of("error.timer.everyFormat", "every must be an ISO-8601 duration, such as PT1H"));
        }
        if (interval.compareTo(MIN_INTERVAL) < 0) {
            return List.of(LocalizedMessage.of(
                    "error.timer.everyTooShort", "every must be at least {0}", MIN_INTERVAL.toString()));
        }
        try {
            interval.toMillis();
        } catch (ArithmeticException e) {
            return List.of(LocalizedMessage.of("error.timer.everyTooLong", "every is too long"));
        }
        return List.of();
    }

    @Override
    public Optional<Instant> nextRun(Map<String, Object> config, Instant previous, Instant now) {
        return interval(config).flatMap(interval -> {
            try {
                long missed = Math.max(0, Duration.between(previous, now).toMillis() / interval.toMillis());
                return Optional.of(previous.plus(interval.multipliedBy(missed + 1)));
            } catch (ArithmeticException | DateTimeException e) {
                return Optional.empty();
            }
        });
    }

    private Optional<Duration> interval(Map<String, Object> config) {
        return validate(config).isEmpty()
                ? Optional.of(Duration.parse(config.get("every").toString()))
                : Optional.empty();
    }
}
