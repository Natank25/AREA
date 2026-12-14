package io.github.natank25.backend.connectors.area;

import io.github.natank25.backend.connectors.ConnectorService;
import org.springframework.stereotype.Component;

/** The {@code area} service of the catalog. */
@Component
public class AreaService implements ConnectorService {

    public static final String KEY = "area";

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String name() {
        return "AREA";
    }

    @Override
    public String description() {
        return "Built-in AREA events and notifications.";
    }
}
