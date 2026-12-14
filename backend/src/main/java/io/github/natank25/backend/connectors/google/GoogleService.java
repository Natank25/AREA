package io.github.natank25.backend.connectors.google;

import io.github.natank25.backend.connectors.ConnectorService;
import org.springframework.stereotype.Component;

/** The {@code google} service of the catalog. */
@Component
public class GoogleService implements ConnectorService {

    public static final String KEY = "google";

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String name() {
        return "Google";
    }

    @Override
    public String description() {
        return "Google account connection.";
    }
}
