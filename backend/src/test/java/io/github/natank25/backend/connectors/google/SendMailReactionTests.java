package io.github.natank25.backend.connectors.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.natank25.backend.connections.ConnectionTokens;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SendMailReactionTests {

    private static final UUID OWNER = UUID.randomUUID();
    private static final String SEND = GoogleService.GMAIL_API_URL + "/upload/gmail/v1/users/me/messages/send";
    private static final String SENT = "{\"id\": \"m1\", \"threadId\": \"t1\", \"labelIds\": [\"SENT\"]}";

    private final ConnectionTokens tokens = mock(ConnectionTokens.class);
    private final RestClient.Builder builder = RestClient.builder();
    // Bound before the reaction is built, so the reaction's client sends its requests here.
    private final MockRestServiceServer server =
            MockRestServiceServer.bindTo(builder).build();
    private final SendMailReaction reaction = new SendMailReaction(tokens, builder);

    @Test
    void sendsTheMailWithTheOwnersToken() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(SEND)))
                .andExpect(method(HttpMethod.POST))
                .andExpect(queryParam("uploadType", "media"))
                .andExpect(header("Authorization", "Bearer owner-token"))
                .andExpect(content().contentType("message/rfc822"))
                .andExpect(content()
                        .string(Matchers.allOf(
                                Matchers.containsString("To: you@example.com\r\n"),
                                Matchers.containsString("Subject: Test from AREA\r\n"),
                                Matchers.containsString("Content-Type: text/plain; charset=UTF-8\r\n"),
                                Matchers.endsWith("\r\n\r\n" + base64("It works") + "\r\n"))))
                .andRespond(withSuccess(SENT, MediaType.APPLICATION_JSON));

        Map<String, Object> output = reaction.run(
                context(Map.of("to", " you@example.com ", "subject", "Test from AREA", "body", "It works")));

        assertThat(output).isEqualTo(Map.of("mail_id", "m1", "thread_id", "t1"));
        server.verify();
    }

    @Test
    void encodesASubjectThatIsNotAscii() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(SEND)))
                .andExpect(
                        content().string(Matchers.containsString("Subject: =?UTF-8?B?" + base64("Réunion") + "?=\r\n")))
                .andRespond(withSuccess(SENT, MediaType.APPLICATION_JSON));

        reaction.run(context(Map.of("to", "you@example.com", "subject", "Réunion", "body", "À demain")));

        server.verify();
    }

    @Test
    void aMissingBodySendsAnEmptyBody() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(SEND)))
                .andExpect(content().string(Matchers.endsWith("Content-Transfer-Encoding: base64\r\n\r\n\r\n")))
                .andRespond(withSuccess(SENT, MediaType.APPLICATION_JSON));

        Map<String, Object> output = reaction.run(context(Map.of("to", "you@example.com", "subject", "Empty")));

        assertThat(output).containsEntry("mail_id", "m1");
        server.verify();
    }

    @Test
    void aMissingThreadGivesAnEmptyText() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(SEND)))
                .andRespond(withSuccess("{\"id\": \"m1\"}", MediaType.APPLICATION_JSON));

        assertThat(reaction.run(context(Map.of("to", "you@example.com", "subject", "Hi"))))
                .isEqualTo(Map.of("mail_id", "m1", "thread_id", ""));
    }

    @Test
    void missingOrBlankFieldsFailWithoutCallingGmail() {
        assertPermanent(Map.of("subject", "Hi"));
        assertPermanent(Map.of("to", "  ", "subject", "Hi"));
        assertPermanent(Map.of("to", "you@example.com"));
        assertPermanent(Map.of("to", "you@example.com", "subject", ""));
        assertPermanent(Map.of("to", 42, "subject", "Hi"));
        verifyNoInteractions(tokens);
        server.verify();
    }

    @Test
    void aLineBreakInAHeaderIsRefused() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");

        assertPermanent(Map.of("to", "you@example.com", "subject", "Hi\r\nBcc: spy@example.com"));
        assertPermanent(Map.of("to", "you@example.com\nBcc: spy@example.com", "subject", "Hi"));
        server.verify();
    }

    @Test
    void anAnswerWithoutIdFailsWithoutRetry() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(SEND))).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertPermanent(Map.of("to", "you@example.com", "subject", "Hi"));
    }

    @Test
    void aServerErrorIsRetryable() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(SEND))).andRespond(withServerError());

        assertThatThrownBy(() -> reaction.run(context(Map.of("to", "you@example.com", "subject", "Hi"))))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isTrue());
    }

    @Test
    void rateLimitingIsRetryable() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(SEND))).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        assertThatThrownBy(() -> reaction.run(context(Map.of("to", "you@example.com", "subject", "Hi"))))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isTrue());
    }

    @Test
    void aRefusedRequestIsNotRetriedAndHidesTheToken() throws Exception {
        when(tokens.accessToken(OWNER, "google")).thenReturn("owner-token");
        server.expect(requestTo(Matchers.startsWith(SEND))).andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertThatThrownBy(() -> reaction.run(context(Map.of("to", "you@example.com", "subject", "Hi"))))
                .isInstanceOf(StepException.class)
                .hasMessageNotContaining("owner-token")
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isFalse());
    }

    @Test
    void isNotIdempotent() {
        // Sending twice sends two mails.
        assertThat(reaction.idempotent()).isFalse();
    }

    @Test
    void definitionUsesTheTypeKey() {
        assertThat(reaction.definition().key()).isEqualTo(reaction.typeKey()).isEqualTo("google.send_mail");
    }

    private void assertPermanent(Map<String, Object> config) {
        assertThatThrownBy(() -> reaction.run(context(new HashMap<>(config))))
                .isInstanceOf(StepException.class)
                .satisfies(e -> assertThat(((StepException) e).isRetryable()).isFalse());
    }

    private static StepContext context(Map<String, Object> config) {
        return new StepContext(UUID.randomUUID(), OWNER, "send", config);
    }

    private static String base64(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
