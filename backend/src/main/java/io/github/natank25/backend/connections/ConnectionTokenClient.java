package io.github.natank25.backend.connections;

import io.github.natank25.backend.common.LocalizedMessage;
import io.github.natank25.backend.connections.TokenRequestException.Reason;
import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.endpoint.OAuth2RefreshTokenGrantRequest;
import org.springframework.security.oauth2.client.endpoint.RestClientAuthorizationCodeTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.RestClientRefreshTokenTokenResponseClient;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.core.endpoint.DefaultMapOAuth2AccessTokenResponseConverter;
import org.springframework.security.oauth2.core.endpoint.OAuth2AccessTokenResponse;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Requests tokens from the token endpoints of connected services. It wraps Spring Security's clients instead of
 * exposing them as beans, because Spring Security would also use those beans to sign users in.
 */
@Component
public class ConnectionTokenClient {

    private static final DefaultMapOAuth2AccessTokenResponseConverter DEFAULT_CONVERTER =
            new DefaultMapOAuth2AccessTokenResponseConverter();

    private final RestClientAuthorizationCodeTokenResponseClient codeClient =
            new RestClientAuthorizationCodeTokenResponseClient();
    private final RestClientRefreshTokenTokenResponseClient refreshClient =
            new RestClientRefreshTokenTokenResponseClient();

    public ConnectionTokenClient(RestClient.Builder restClientBuilder) {
        OAuth2AccessTokenResponseHttpMessageConverter tokenConverter =
                new OAuth2AccessTokenResponseHttpMessageConverter();
        tokenConverter.setAccessTokenResponseConverter(ConnectionTokenClient::convert);
        OAuth2ErrorResponseErrorHandler errorHandler = new OAuth2ErrorResponseErrorHandler();
        RestClient restClient = restClientBuilder
                .clone()
                .configureMessageConverters(
                        converters -> converters.registerDefaults().addCustomConverter(tokenConverter))
                // Reads the OAuth error code of a 400 response.
                .defaultStatusHandler(
                        HttpStatusCode::isError,
                        (request, response) ->
                                errorHandler.handleError(request.getURI(), request.getMethod(), response))
                .build();
        codeClient.setRestClient(restClient);
        refreshClient.setRestClient(restClient);
    }

    /** @throws TokenRequestException when the provider refuses the code or sends an unusable response */
    public OAuth2AccessTokenResponse exchange(OAuth2AuthorizationCodeGrantRequest request) {
        return request(() -> codeClient.getTokenResponse(request));
    }

    /**
     * Gets a new access token. The response carries {@code refreshToken} and {@code scopes} again when the provider
     * sends no new ones.
     *
     * @throws TokenRequestException when the provider refuses the refresh token or sends an unusable response
     */
    OAuth2AccessTokenResponse refresh(
            ClientRegistration registration, String accessToken, String refreshToken, Set<String> scopes) {
        OAuth2RefreshTokenGrantRequest request = new OAuth2RefreshTokenGrantRequest(
                registration,
                new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, accessToken, null, null, scopes),
                new OAuth2RefreshToken(refreshToken, null));
        return request(() -> refreshClient.getTokenResponse(request));
    }

    /**
     * When the access token expires, or null when the provider gave it no lifetime. Spring Security would make up a
     * one-second lifetime.
     */
    public static Instant expiresAt(OAuth2AccessTokenResponse response) {
        return response.getAdditionalParameters().containsKey(OAuth2ParameterNames.EXPIRES_IN)
                ? response.getAccessToken().getExpiresAt()
                : null;
    }

    private static OAuth2AccessTokenResponse request(Supplier<OAuth2AccessTokenResponse> call) {
        OAuth2AccessTokenResponse response;
        try {
            response = call.get();
        } catch (OAuth2AuthorizationException exception) {
            throw failure(exception);
        }
        if (!OAuth2AccessToken.TokenType.BEARER.equals(response.getAccessToken().getTokenType())) {
            throw new TokenRequestException(
                    Reason.REJECTED,
                    LocalizedMessage.of("error.token.unsupportedType", "Provider returned an unsupported token type"));
        }
        return response;
    }

    private static TokenRequestException failure(OAuth2AuthorizationException exception) {
        if (OAuth2ErrorCodes.INVALID_GRANT.equals(exception.getError().getErrorCode())) {
            return new TokenRequestException(
                    Reason.INVALID_GRANT,
                    LocalizedMessage.of("error.token.invalidGrant", "Provider no longer accepts the grant"));
        }
        Throwable cause = exception.getCause();
        if (cause instanceof RestClientResponseException response) {
            HttpStatusCode status = response.getStatusCode();
            boolean temporary = status.is5xxServerError() || status.isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS);
            return new TokenRequestException(
                    temporary ? Reason.UNAVAILABLE : Reason.REJECTED,
                    LocalizedMessage.of(
                            "error.token.status",
                            "Provider answered with status {0}",
                            Integer.toString(status.value())));
        }
        if (cause != null && cause.getCause() instanceof IOException) {
            return new TokenRequestException(
                    Reason.UNAVAILABLE,
                    LocalizedMessage.of("error.token.unreachable", "Provider could not be reached"));
        }
        return new TokenRequestException(
                Reason.REJECTED,
                LocalizedMessage.of(
                        "error.token.rejected", "Provider refused the request or returned an invalid token response"));
    }

    /** Spring Security's conversion, keeping {@code expires_in} and refusing a lifetime it would silently replace. */
    private static OAuth2AccessTokenResponse convert(Map<String, Object> parameters) {
        OAuth2AccessTokenResponse response = DEFAULT_CONVERTER.convert(parameters);
        Object expiresIn = parameters.get(OAuth2ParameterNames.EXPIRES_IN);
        if (expiresIn == null) {
            return response;
        }
        if (Long.parseLong(expiresIn.toString()) <= 0) {
            throw new IllegalArgumentException("The token lifetime must be positive");
        }
        Map<String, Object> additionalParameters = new LinkedHashMap<>(response.getAdditionalParameters());
        additionalParameters.put(OAuth2ParameterNames.EXPIRES_IN, expiresIn);
        return OAuth2AccessTokenResponse.withResponse(response)
                .additionalParameters(additionalParameters)
                .build();
    }
}
