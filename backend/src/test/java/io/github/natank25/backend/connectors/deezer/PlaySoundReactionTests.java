package io.github.natank25.backend.connectors.deezer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class PlaySoundReactionTests {

    private static final String TRACK = DeezerService.API_URL + "/track/12345";
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server =
            MockRestServiceServer.bindTo(builder).build();
    private final PlaySoundReaction reaction = new PlaySoundReaction(builder);

    @Test
    void returnsTrackDetailsAndPreviewUrl() throws Exception {
        server.expect(requestTo(TRACK))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                    {"id":12345,"title":"Test track","artist":{"name":"Test artist"},
                     "preview":"https://cdns-preview-1.dzcdn.net/stream/preview.mp3"}
                    """, MediaType.APPLICATION_JSON));

        assertThat(reaction.run(context(Map.of("track_id", "12345"))))
                .isEqualTo(Map.of(
                        "preview_url", "https://cdns-preview-1.dzcdn.net/stream/preview.mp3",
                        "title", "Test track",
                        "artist", "Test artist"));
        server.verify();
    }

    @Test
    void missingOrInvalidTrackIdFailsWithoutCallingDeezer() {
        assertPermanent(Map.of());
        assertPermanent(Map.of("track_id", ""));
        assertPermanent(Map.of("track_id", "0"));
        assertPermanent(Map.of("track_id", "../other"));
        assertPermanent(Map.of("track_id", 12345));
        server.verify();
    }

    @Test
    void anUnavailablePreviewFailsPermanently() {
        server.expect(requestTo(TRACK)).andRespond(withSuccess("""
            {"id":12345,"title":"Test track","artist":{"name":"Test artist"},"preview":""}
            """, MediaType.APPLICATION_JSON));

        assertPermanent(Map.of("track_id", "12345"));
        server.verify();
    }

    @Test
    void aPreviewOutsideDeezerIsRejected() {
        server.expect(requestTo(TRACK)).andRespond(withSuccess("""
            {"id":12345,"title":"Test track","artist":{"name":"Test artist"},
             "preview":"https://example.com/preview.mp3"}
            """, MediaType.APPLICATION_JSON));

        assertPermanent(Map.of("track_id", "12345"));
        server.verify();
    }

    @Test
    void anApiErrorFailsPermanently() {
        server.expect(requestTo(TRACK)).andRespond(withSuccess("""
            {"error":{"message":"Track not found"}}
            """, MediaType.APPLICATION_JSON));

        assertPermanent(Map.of("track_id", "12345"));
        server.verify();
    }

    @Test
    void rateLimitingIsRetryable() {
        server.expect(requestTo(TRACK)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertRetryable(Map.of("track_id", "12345"));
        server.verify();
    }

    @Test
    void aServerErrorIsRetryable() {
        server.expect(requestTo(TRACK)).andRespond(withServerError());

        assertRetryable(Map.of("track_id", "12345"));
        server.verify();
    }

    @Test
    void resolvingAPreviewIsIdempotent() {
        assertThat(reaction.idempotent()).isTrue();
    }

    @Test
    void definitionUsesTheTypeKey() {
        assertThat(reaction.definition().key()).isEqualTo(reaction.typeKey()).isEqualTo("deezer.play_sound");
    }

    private void assertPermanent(Map<String, Object> config) {
        assertThatThrownBy(() -> reaction.run(context(new HashMap<>(config))))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isFalse());
    }

    private void assertRetryable(Map<String, Object> config) {
        assertThatThrownBy(() -> reaction.run(context(config)))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isTrue());
    }

    private static StepContext context(Map<String, Object> config) {
        return new StepContext(UUID.randomUUID(), UUID.randomUUID(), "sound", config);
    }
}
