package io.github.natank25.backend.connectors.google;

import io.github.natank25.backend.common.LocalizedMessage;
import io.github.natank25.backend.connections.ConnectionTokens;
import io.github.natank25.backend.connectors.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class MailReceivedAction implements PolledTrigger {
    public static final String TYPE_KEY = "google.mail_received";

    private final ConnectionTokens tokens;
    private final RestClient http;

    public MailReceivedAction(ConnectionTokens tokens, RestClient.Builder http) {
        this.tokens = tokens;
        this.http = http.clone()
                .baseUrl(GoogleService.GMAIL_API_URL + "/gmail/v1/users/me/messages")
                .build();
    }

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Mail Received",
                "Starts when a new email arrives",
                List.of(),
                List.of(
                        new OutputDefinition("mail_id", "Mail ID", "string", "The Google id of the received mail"),
                        new OutputDefinition("subject", "Mail Subject", "string", "The subject of the received mail"),
                        new OutputDefinition("body", "Mail Body", "string", "The body of the received mail")),
                List.of("mail"));
    }

    @Override
    public List<LocalizedMessage> validate(Map<String, Object> config) {
        return List.of();
    }

    private static PolledEvent messageToPolledEvent(Message mail) {
        return new PolledEvent(
                mail.id(),
                Map.of(
                        "mail_id",
                        mail.id(),
                        "subject",
                        getFromHeader(mail.payload(), "Subject"),
                        "body",
                        textFromPayload(mail.payload())));
    }

    @Override
    public PollResult poll(PollRequest request) throws StepException {
        if (!(request.state().get("since") instanceof String since) || !since.matches("\\d+")) {
            return new PollResult(
                    List.of(), Map.of("since", Long.toString((Instant.now().toEpochMilli()))));
        }
        long sinceMilli = Long.parseLong(since);
        String token = tokens.accessToken(request.ownerId(), GoogleService.KEY);

        MessageList messageList = GoogleCalls.call(() -> http.get()
                .uri(uri ->
                        uri.queryParam("q", "after:" + (sinceMilli / 1000 - 1)).build())
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve()
                .body(MessageList.class));

        List<Message> mails = new ArrayList<>();
        if (messageList != null && messageList.messages() != null) {
            for (MessageRef ref : messageList.messages()) {
                if (ref.id() == null) {
                    continue;
                }
                Message mail = GoogleCalls.call(() -> http.get()
                        .uri(uri ->
                                uri.path("/{id}").queryParam("format", "full").build(ref.id()))
                        .headers(headers -> headers.setBearerAuth(token))
                        .retrieve()
                        .body(Message.class));
                if (mail != null
                        && mail.id() != null
                        && mail.internalDate() != null
                        && Long.parseLong(mail.internalDate()) > sinceMilli) {
                    mails.add(mail);
                }
            }
        }
        mails.sort(Comparator.comparingLong(mail -> Long.parseLong(mail.internalDate())));

        List<PolledEvent> events =
                mails.stream().map(MailReceivedAction::messageToPolledEvent).toList();
        String next = mails.isEmpty() ? since : mails.getLast().internalDate();
        return new PollResult(events, Map.of("since", next));
    }

    private static String getFromHeader(Payload payload, String fieldName) {
        if (payload == null || payload.headers() == null) return "";
        return payload.headers().stream()
                .filter(header -> fieldName.equalsIgnoreCase(header.name()))
                .map(header -> Objects.toString(header.value(), ""))
                .findFirst()
                .orElse("");
    }

    private static String textFromPayload(Payload payload) {
        if (payload == null) return "";
        if ("text/plain".equals(payload.mimeType())
                && payload.body() != null
                && payload.body().data() != null) {
            return new String(Base64.getUrlDecoder().decode(payload.body().data()), StandardCharsets.UTF_8);
        }
        if (payload.parts() != null) {
            for (Payload child : payload.parts()) {
                String text = textFromPayload(child);
                if (!text.isEmpty()) return text;
            }
        }
        return "";
    }

    record MessageList(List<MessageRef> messages) {}

    record MessageRef(String id) {}

    record Message(String id, String internalDate, Payload payload) {}

    record Payload(String mimeType, List<Header> headers, Body body, List<Payload> parts) {}

    record Header(String name, String value) {}

    record Body(String data) {}
}
