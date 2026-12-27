package io.github.natank25.backend.connectors.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.natank25.backend.connections.ConnectionTokens;
import io.github.natank25.backend.connectors.PollRequest;
import io.github.natank25.backend.connectors.PollResult;
import io.github.natank25.backend.connectors.PolledEvent;
import io.github.natank25.backend.connectors.StepException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class MailReceivedActionTests {

    private static final UUID OWNER = UUID.randomUUID();
    private static final String MESSAGES = GoogleService.GMAIL_API_URL + "/gmail/v1/users/me/messages";
    private static final long SINCE = 1_766_563_200_000L;
    private static final Map<String, Object> STATE = Map.of("since", Long.toString(SINCE));

    private final ConnectionTokens tokens = mock(ConnectionTokens.class);
    private final RestClient.Builder builder = RestClient.builder();
    // Bound before the action is built, so the action's client sends its requests here.
    private final MockRestServiceServer server =
            MockRestServiceServer.bindTo(builder).build();
    private final MailReceivedAction action = new MailReceivedAction(tokens, builder);

    @Test
    void theFirstPollSetsThePositionWithoutCallingGmail() throws StepException {
        PollResult result = action.poll(new PollRequest(OWNER, Map.of(), Map.of()));

        assertThat(result.events()).isEmpty();
        assertThat(result.state().get("since")).isInstanceOf(String.class);
        assertThat((String) result.state().get("since")).matches("\\d+");
        verifyNoInteractions(tokens);
        server.verify();
    }

    @Test
    void anInvalidPositionIsTreatedAsAFirstPoll() throws StepException {
        PollResult result = action.poll(new PollRequest(OWNER, Map.of(), Map.of("since", "yesterday")));

        assertThat(result.events()).isEmpty();
        assertThat((String) result.state().get("since")).matches("\\d+");
        server.verify();
    }

    @Test
    void returnsTheNewMailsOldestFirstAndMovesThePosition() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        // Gmail lists the newest first. m0 is not newer than the position, so it is dropped.
        server.expect(requestTo(Matchers.startsWith(MESSAGES + "?")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("q", "after:" + (SINCE / 1000 - 1)))
                .andExpect(header("Authorization", "Bearer owner-token"))
                .andRespond(json("{\"messages\": [{\"id\": \"m2\"}, {\"id\": \"m1\"}, {\"id\": \"m0\"}]}"));
        expectMessage("m2", SINCE + 120_000, "Second", "Bye");
        expectMessage("m1", SINCE + 60_000, "First", "Hello");
        expectMessage("m0", SINCE, "Old", "Already seen");

        PollResult result = action.poll(new PollRequest(OWNER, Map.of(), STATE));

        assertThat(result.events())
                .containsExactly(
                        new PolledEvent("m1", Map.of("mail_id", "m1", "subject", "First", "body", "Hello")),
                        new PolledEvent("m2", Map.of("mail_id", "m2", "subject", "Second", "body", "Bye")));
        assertThat(result.state()).isEqualTo(Map.of("since", Long.toString(SINCE + 120_000)));
        server.verify();
    }

    @Test
    void readsTheTextPartOfAMultipartMail() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(MESSAGES + "?")))
                .andRespond(json("{\"messages\": [{\"id\": \"m1\"}]}"));
        server.expect(requestTo(Matchers.startsWith(MESSAGES + "/m1")))
                .andExpect(queryParam("format", "full"))
                .andRespond(json("""
                    {"id": "m1", "internalDate": "%d", "payload": {
                      "mimeType": "multipart/alternative",
                      "headers": [{"name": "Subject", "value": "Réunion"}],
                      "parts": [
                        {"mimeType": "text/html", "body": {"data": "%s"}},
                        {"mimeType": "text/plain", "body": {"data": "%s"}}
                      ]}}
                    """.formatted(SINCE + 1, base64Url("<p>À demain</p>"), base64Url("À demain"))));

        PollResult result = action.poll(new PollRequest(OWNER, Map.of(), STATE));

        assertThat(result.events())
                .containsExactly(
                        new PolledEvent("m1", Map.of("mail_id", "m1", "subject", "Réunion", "body", "À demain")));
        server.verify();
    }

    @Test
    void aMailWithoutSubjectOrTextGivesEmptyTexts() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(MESSAGES + "?")))
                .andRespond(json("{\"messages\": [{\"id\": \"m1\"}]}"));
        server.expect(requestTo(Matchers.startsWith(MESSAGES + "/m1")))
                .andRespond(
                        json("{\"id\": \"m1\", \"internalDate\": \"%d\", \"payload\": {\"mimeType\": \"text/html\"}}"
                                .formatted(SINCE + 1)));

        PollResult result = action.poll(new PollRequest(OWNER, Map.of(), STATE));

        assertThat(result.events())
                .containsExactly(new PolledEvent("m1", Map.of("mail_id", "m1", "subject", "", "body", "")));
        server.verify();
    }

    @Test
    void noNewMailKeepsThePosition() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        // Gmail leaves "messages" out when nothing matches.
        server.expect(requestTo(Matchers.startsWith(MESSAGES + "?"))).andRespond(json("{\"resultSizeEstimate\": 0}"));

        PollResult result = action.poll(new PollRequest(OWNER, Map.of(), STATE));

        assertThat(result.events()).isEmpty();
        assertThat(result.state()).isEqualTo(STATE);
        server.verify();
    }

    @Test
    void aServerErrorIsRetryable() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(MESSAGES + "?"))).andRespond(withServerError());

        assertThatThrownBy(() -> action.poll(new PollRequest(OWNER, Map.of(), STATE)))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isTrue());
    }

    @Test
    void rateLimitingIsRetryable() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(MESSAGES + "?")))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> action.poll(new PollRequest(OWNER, Map.of(), STATE)))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isTrue());
    }

    @Test
    void aRefusedTokenIsNotRetriedAndIsNotShown() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(MESSAGES + "?"))).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> action.poll(new PollRequest(OWNER, Map.of(), STATE)))
                .isInstanceOf(StepException.class)
                .hasMessageNotContaining("owner-token")
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isFalse());
    }

    @Test
    void aFailureWhileReadingAMailFailsThePoll() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(MESSAGES + "?")))
                .andRespond(json("{\"messages\": [{\"id\": \"m1\"}]}"));
        server.expect(requestTo(Matchers.startsWith(MESSAGES + "/m1"))).andRespond(withServerError());

        assertThatThrownBy(() -> action.poll(new PollRequest(OWNER, Map.of(), STATE)))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isTrue());
    }

    @Test
    void acceptsAnyConfig() {
        assertThat(action.validate(Map.of())).isEmpty();
    }

    @Test
    void definitionUsesTheTypeKey() {
        assertThat(action.definition().key()).isEqualTo(action.typeKey()).isEqualTo("google.mail_received");
    }

    private void expectMessage(String id, long internalDate, String subject, String body) {
        server.expect(requestTo(Matchers.startsWith(MESSAGES + "/" + id)))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("format", "full"))
                .andExpect(header("Authorization", "Bearer owner-token"))
                .andRespond(json("""
                    {"id": "%s", "internalDate": "%d", "payload": {
                      "mimeType": "text/plain",
                      "headers": [{"name": "From", "value": "a@example.com"}, {"name": "Subject", "value": "%s"}],
                      "body": {"data": "%s"}}}
                    """.formatted(id, internalDate, subject, base64Url(body))));
    }

    private static org.springframework.test.web.client.ResponseCreator json(String body) {
        return withSuccess(body, MediaType.APPLICATION_JSON);
    }

    /** Gmail sends the parts in base64url, without padding. */
    private static String base64Url(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
