package io.github.natank25.backend.connectors.google;

import io.github.natank25.backend.connectors.ConnectorService;
import io.github.natank25.backend.connectors.OAuthDefinition;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** The {@code google} service of the catalog. */
@Component
public class GoogleService implements ConnectorService {

    public static final String KEY = "google";
    public static final String GMAIL_API_URL = "https://gmail.googleapis.com";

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

    /** {@code access_type=offline} asks Google for a refresh token. */
    @Override
    public Optional<OAuthDefinition> oauth() {
        return Optional.of(new OAuthDefinition(
                "https://accounts.google.com/o/oauth2/v2/auth",
                "https://oauth2.googleapis.com/token",
                List.of("https://www.googleapis.com/auth/gmail.readonly", "https://www.googleapis.com/auth/gmail.send"),
                Map.of("access_type", "offline")));
    }
}
