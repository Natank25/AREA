package io.github.natank25.backend.connectors.google;

import io.github.natank25.backend.connections.ConnectionOAuthProperties;
import io.github.natank25.backend.connections.ConnectionStatus;
import io.github.natank25.backend.connections.ConnectionTokenEncryption;
import io.github.natank25.backend.connections.ServiceConnection;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.ParameterDefinition;
import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** Sends a plain-text email through the connected Google account. */
@Component
public class GoogleSendMailReaction implements ReactionRunner {

    public static final String TYPE_KEY = "google.send_mail";
    private static final String GMAIL_SEND_SCOPE = "https://www.googleapis.com/auth/gmail.send";
    private static final String GMAIL_SEND_URI = "https://gmail.googleapis.com/gmail/v1/users/me/messages/send";
    private static final long REFRESH_BEFORE_EXPIRY_SECONDS = 60;

    private final ServiceConnectionRepository connections;
    private final ConnectionTokenEncryption encryption;
    private final ConnectionOAuthProperties oauthProperties;
    private final RestClient restClient;

    public GoogleSendMailReaction(
            ServiceConnectionRepository connections,
            ConnectionTokenEncryption encryption,
            ConnectionOAuthProperties oauthProperties,
            RestClient.Builder restClientBuilder) {
        this.connections = connections;
        this.encryption = encryption;
        this.oauthProperties = oauthProperties;
        this.restClient = restClientBuilder.build();
    }

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Send an email",
                "Sends a plain-text email from the connected Google account.",
                List.of(
                        ParameterDefinition.required("to", "To", "string", "Recipient email address."),
                        ParameterDefinition.required("subject", "Subject", "string", "Email subject."),
                        ParameterDefinition.required("body", "Body", "string", "Plain-text email body.")),
                List.of(new OutputDefinition("messageId", "Message ID", "string", "Identifier returned by Gmail.")));
    }

    @Override
    public Map<String, Object> run(StepContext context) throws StepException {
        String to = requiredText(context.config().get("to"), "to");
        String subject = requiredText(context.config().get("subject"), "subject");
        String body = requiredBody(context.config().get("body"));
        rejectHeaderBreaks(to, "to");
        rejectHeaderBreaks(subject, "subject");

        ServiceConnection connection = connections
                .findByUserIdAndServiceKey(context.ownerId(), GoogleService.KEY)
                .filter(candidate -> candidate.getStatus() == ConnectionStatus.ACTIVE)
                .orElseThrow(() -> StepException.permanent("Google is not connected for this account"));
        if (!connection.getScopes().contains(GMAIL_SEND_SCOPE)) {
            throw StepException.permanent("Google connection does not have Gmail send permission; reconnect Google");
        }
        String accessToken = accessToken(connection);

        String raw = "To: " + to + "\r\n"
                + "Subject: " + subject + "\r\n"
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: text/plain; charset=UTF-8\r\n"
                + "Content-Transfer-Encoding: base64\r\n"
                + "\r\n"
                + Base64.getEncoder().encodeToString(body.getBytes(StandardCharsets.UTF_8));
        String encodedMessage =
                Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));

        try {
            Map<String, Object> response = restClient
                    .post()
                    .uri(GMAIL_SEND_URI)
                    .headers(headers -> headers.setBearerAuth(accessToken))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("raw", encodedMessage))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            Object messageId = response == null ? null : response.get("id");
            if (!(messageId instanceof String id) || id.isBlank()) {
                throw StepException.permanent("Gmail returned an invalid send response");
            }
            return Map.of("messageId", id);
        } catch (RestClientResponseException exception) {
            throw sendFailure(exception.getStatusCode());
        } catch (RestClientException exception) {
            throw StepException.permanent("Gmail send outcome is unknown; check sent mail before retrying");
        }
    }

    private String accessToken(ServiceConnection connection) throws StepException {
        byte[] storedToken = connection.getAccessToken();
        if (storedToken == null || storedToken.length == 0) {
            throw StepException.permanent("Google connection has no access token; reconnect Google");
        }
        Instant expiresAt = connection.getExpiresAt();
        if (expiresAt == null || expiresAt.isAfter(Instant.now().plusSeconds(REFRESH_BEFORE_EXPIRY_SECONDS))) {
            return new String(encryption.decrypt(storedToken), StandardCharsets.UTF_8);
        }

        byte[] storedRefreshToken = connection.getRefreshToken();
        if (storedRefreshToken == null || storedRefreshToken.length == 0) {
            throw StepException.permanent("Google connection expired; reconnect Google");
        }
        ConnectionOAuthProperties.Provider provider = oauthProperties.getOauth().get(GoogleService.KEY);
        if (provider == null || !provider.isConfigured()) {
            throw StepException.permanent("Google OAuth is not configured on this server");
        }
        String refreshToken = new String(encryption.decrypt(storedRefreshToken), StandardCharsets.UTF_8);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        form.add("client_id", provider.getClientId());
        form.add("client_secret", provider.getClientSecret());
        try {
            Map<String, Object> response = restClient
                    .post()
                    .uri(provider.getTokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(form)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            Object refreshedToken = response == null ? null : response.get("access_token");
            if (!(refreshedToken instanceof String token) || token.isBlank()) {
                throw StepException.permanent("Google returned an invalid token refresh response");
            }
            Object tokenType = response.get("token_type");
            if (!(tokenType instanceof String type) || !"bearer".equalsIgnoreCase(type)) {
                throw StepException.permanent("Google returned an unsupported token type during refresh");
            }
            Object expiresIn = response.get("expires_in");
            if (!(expiresIn instanceof Number seconds) || seconds.longValue() <= 0) {
                throw StepException.permanent("Google returned an invalid token expiration");
            }
            connection.setAccessToken(encryption.encrypt(token.getBytes(StandardCharsets.UTF_8)));
            Object rotatedRefreshToken = response.get("refresh_token");
            if (rotatedRefreshToken instanceof String rotated && !rotated.isBlank()) {
                connection.setRefreshToken(encryption.encrypt(rotated.getBytes(StandardCharsets.UTF_8)));
            }
            connection.setExpiresAt(Instant.now().plusSeconds(seconds.longValue()));
            connections.save(connection);
            return token;
        } catch (RestClientResponseException exception) {
            throw providerFailure("Google authorization expired; reconnect Google", exception.getStatusCode());
        } catch (RestClientException exception) {
            throw StepException.retryable("Google token refresh failed temporarily", exception);
        }
    }

    private static StepException providerFailure(String message, HttpStatusCode status) {
        if (status.is4xxClientError() && status.value() != 429) {
            return StepException.permanent(message + "; check the connection and email configuration");
        }
        return new StepException(message + " (HTTP " + status.value() + ")", true);
    }

    private static StepException sendFailure(HttpStatusCode status) {
        String message = "Gmail could not send the email (HTTP " + status.value() + ")";
        if (status.value() == 429) {
            return new StepException(message, true);
        }
        if (status.is5xxServerError()) {
            return StepException.permanent("Gmail send outcome is unknown; check sent mail before retrying");
        }
        return StepException.permanent(message + "; check the connection and email configuration");
    }

    private static String requiredText(Object value, String name) throws StepException {
        if (!(value instanceof String text) || text.isBlank()) {
            throw StepException.permanent("google.send_mail needs a non-empty '" + name + "'");
        }
        return text.strip();
    }

    private static String requiredBody(Object value) throws StepException {
        if (!(value instanceof String body)) {
            throw StepException.permanent("google.send_mail needs a 'body'");
        }
        return body;
    }

    private static void rejectHeaderBreaks(String value, String name) throws StepException {
        if (value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) {
            throw StepException.permanent("google.send_mail '" + name + "' must not contain line breaks");
        }
    }
}
