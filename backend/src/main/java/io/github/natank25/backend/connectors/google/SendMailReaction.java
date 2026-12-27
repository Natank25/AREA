package io.github.natank25.backend.connectors.google;

import io.github.natank25.backend.connections.ConnectionTokens;
import io.github.natank25.backend.connectors.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class SendMailReaction implements ReactionRunner {

    public static final String TYPE_KEY = "google.send_mail";

    private final ConnectionTokens tokens;
    private final RestClient http;

    public SendMailReaction(ConnectionTokens tokens, RestClient.Builder http) {
        this.tokens = tokens;
        this.http = http.clone()
                .baseUrl(GoogleService.GMAIL_API_URL + "/upload/gmail/v1/users/me/messages/send")
                .build();
    }

    @Override
    public Map<String, Object> run(StepContext context) throws StepException {
        Map<String, Object> config = context.config();
        if (!(config.get("to") instanceof String to) || to.isBlank()) {
            throw StepException.permanent(TYPE_KEY + " needs a 'to'");
        }
        if (!(config.get("subject") instanceof String subject) || subject.isBlank()) {
            throw StepException.permanent(TYPE_KEY + " needs a 'subject'");
        }
        String body = config.get("body") instanceof String text ? text : "";

        String token = tokens.accessToken(context.ownerId(), GoogleService.KEY);
        SentMail sent = sendMail(token, to.strip(), subject, body);
        if (sent == null || sent.id() == null) {
            throw StepException.permanent("Gmail returned no message");
        }
        return Map.of("mail_id", sent.id(), "thread_id", Objects.toString(sent.threadId(), ""));
    }

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Sends an email",
                "Sends an email from your Gmail account.",
                List.of(
                        ParameterDefinition.required("to", "To", "string", "Email address of the recipient."),
                        ParameterDefinition.required("subject", "Subject", "string", "Subject of the email."),
                        ParameterDefinition.optional("body", "Body", "string", "Body of the email.")),
                List.of(
                        new OutputDefinition("mail_id", "Mail ID", "string", "The Google id of the sent mail."),
                        new OutputDefinition(
                                "thread_id",
                                "Thread ID",
                                "string",
                                "The Google id of the conversation of the sent mail.")),
                List.of("email", "communication"));
    }

    private SentMail sendMail(String token, String to, String subject, String body) throws StepException {
        byte[] message = createMessage(to, subject, body);
        return GoogleCalls.call(() -> http.post()
                .uri(uri -> uri.queryParam("uploadType", "media").build())
                .headers(headers -> headers.setBearerAuth(token))
                .contentType(MESSAGE_RFC822)
                .body(message)
                .retrieve()
                .body(SentMail.class));
    }

    private static byte[] createMessage(String to, String subject, String body) throws StepException {
        String message = "To: " + singleLine("to", to) + "\r\n"
                + "Subject: " + encodedWord(singleLine("subject", subject)) + "\r\n"
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: text/plain; charset=UTF-8\r\n"
                + "Content-Transfer-Encoding: base64\r\n"
                + "\r\n"
                + Base64.getMimeEncoder().encodeToString(body.getBytes(StandardCharsets.UTF_8)) + "\r\n";
        return message.getBytes(StandardCharsets.US_ASCII);
    }

    private static String singleLine(String field, String value) throws StepException {
        if (value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) {
            throw StepException.permanent(TYPE_KEY + ": '" + field + "' must not contain a line break");
        }
        return value;
    }

    private static String encodedWord(String value) {
        if (value.chars().allMatch(c -> c >= 0x20 && c < 0x7f)) {
            return value;
        }
        return "=?UTF-8?B?" + Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8)) + "?=";
    }

    private static final MediaType MESSAGE_RFC822 = new MediaType("message", "rfc822");

    record SentMail(String id, String threadId) {}
}
