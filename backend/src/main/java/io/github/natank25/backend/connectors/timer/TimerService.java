package io.github.natank25.backend.connectors.timer;

import io.github.natank25.backend.connectors.ConnectorService;
import org.springframework.stereotype.Component;

/** The {@code timer} service of the catalog. */
@Component
public class TimerService implements ConnectorService {

    public static final String KEY = "timer";

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String name() {
        return "Timer";
    }

    @Override
    public String description() {
        return "Starts workflows on a schedule.";
    }
}
