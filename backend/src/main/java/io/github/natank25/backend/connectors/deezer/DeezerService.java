package io.github.natank25.backend.connectors.deezer;

import io.github.natank25.backend.connectors.ConnectorService;
import org.springframework.stereotype.Component;

/** The {@code deezer} service of the catalog. */
@Component
public class DeezerService implements ConnectorService {

    public static final String KEY = "deezer";
    public static final String API_URL = "https://api.deezer.com";

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String name() {
        return "Deezer";
    }

    @Override
    public String description() {
        return "Deezer track previews.";
    }
}
