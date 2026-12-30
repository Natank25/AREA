package io.github.natank25.backend.connectors.deezer;

import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.ParameterDefinition;
import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Makes a Deezer track preview available in the web run history. */
@Component
public class PlaySoundReaction implements ReactionRunner {

    public static final String TYPE_KEY = "deezer.play_sound";

    private final RestClient http;

    public PlaySoundReaction(RestClient.Builder http) {
        this.http = http.clone().baseUrl(DeezerService.API_URL).build();
    }

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Play a sound",
                "Provides a Deezer track preview that can be played from the web run history.",
                List.of(ParameterDefinition.required("track_id", "Track ID", "string", "Numeric Deezer track ID.")),
                List.of(
                        new OutputDefinition("preview_url", "Preview", "string", "URL of the Deezer audio preview."),
                        new OutputDefinition("title", "Title", "string", "Title of the track."),
                        new OutputDefinition("artist", "Artist", "string", "Artist of the track.")),
                List.of("music", "audio"));
    }

    @Override
    public boolean idempotent() {
        return true;
    }

    @Override
    public Map<String, Object> run(StepContext context) throws StepException {
        Object configuredId = context.config().get("track_id");
        if (!(configuredId instanceof String trackId) || !trackId.matches("[1-9][0-9]*")) {
            throw StepException.permanent(TYPE_KEY + " needs a numeric 'track_id'");
        }

        Track track;
        try {
            track = http.get().uri("/track/{id}", trackId).retrieve().body(Track.class);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)) {
                throw StepException.retryable("Deezer is rate limiting the requests", e);
            }
            throw StepException.permanent(
                    "Deezer refused the track request: " + e.getStatusCode().value());
        } catch (RestClientException e) {
            throw StepException.retryable("Deezer is not reachable", e);
        }

        if (track == null
                || track.error() != null
                || track.title() == null
                || track.title().isBlank()
                || track.artist() == null
                || track.artist().name() == null
                || track.artist().name().isBlank()
                || !isDeezerPreview(track.preview())) {
            throw StepException.permanent("Deezer returned no playable preview for track " + trackId);
        }

        return Map.of(
                "preview_url",
                track.preview(),
                "title",
                track.title(),
                "artist",
                track.artist().name());
    }

    private static boolean isDeezerPreview(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(value);
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme())
                    && host != null
                    && (host.equals("dzcdn.net") || host.endsWith(".dzcdn.net"))
                    && uri.getUserInfo() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    record Track(String title, Artist artist, String preview, DeezerError error) {}

    record Artist(String name) {}

    record DeezerError(String message) {}
}
