package io.github.natank25.backend.connectors.timer;

import io.github.natank25.backend.connectors.ScheduledTrigger;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Fires at a fixed interval, given as an ISO-8601 duration: {@code {"every": "PT1H"}}. */
@Component
public class EveryTrigger implements ScheduledTrigger {

    public static final String TYPE_KEY = "timer.every";

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public Optional<Instant> nextRun(Map<String, Object> config, Instant previous, Instant now) {
        return interval(config).map(interval -> {
            long missed = Math.max(0, Duration.between(previous, now).toMillis() / interval.toMillis());
            return previous.plus(interval.multipliedBy(missed + 1));
        });
    }

    private static Optional<Duration> interval(Map<String, Object> config) {
        Object every = config.get("every");
        if (every == null) {
            return Optional.empty();
        }
        try {
            Duration interval = Duration.parse(every.toString());
            return interval.isZero() || interval.isNegative() ? Optional.empty() : Optional.of(interval);
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
