package io.github.natank25.backend.api.connections;

import io.github.natank25.backend.auth.AuthException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.endpoint.RestClientAuthorizationCodeTokenResponseClient;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.security.oauth2.core.endpoint.DefaultMapOAuth2AccessTokenResponseConverter;
import org.springframework.security.oauth2.core.endpoint.OAuth2AccessTokenResponse;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Exchanges authorization codes with the token endpoints of connected services. It wraps Spring Security's client
 * instead of exposing it as a bean, because Spring Security would also use that bean to sign users in.
 */
@Component
@Profile("api")
class ConnectionTokenClient {

    private static final DefaultMapOAuth2AccessTokenResponseConverter DEFAULT_CONVERTER =
            new DefaultMapOAuth2AccessTokenResponseConverter();

    private final RestClientAuthorizationCodeTokenResponseClient client =
            new RestClientAuthorizationCodeTokenResponseClient();

    ConnectionTokenClient(RestClient.Builder restClientBuilder) {
        OAuth2AccessTokenResponseHttpMessageConverter tokenConverter =
                new OAuth2AccessTokenResponseHttpMessageConverter();
        tokenConverter.setAccessTokenResponseConverter(ConnectionTokenClient::convert);
        client.setRestClient(restClientBuilder
                .clone()
                .configureMessageConverters(
                        converters -> converters.registerDefaults().addCustomConverter(tokenConverter))
                .build());
    }

    /** @throws AuthException 502 when the provider refuses the code or sends an unusable response */
    OAuth2AccessTokenResponse exchange(OAuth2AuthorizationCodeGrantRequest request) {
        OAuth2AccessTokenResponse response;
        try {
            response = client.getTokenResponse(request);
        } catch (OAuth2AuthorizationException exception) {
            throw new AuthException(HttpStatus.BAD_GATEWAY, "Service token exchange failed");
        }
        if (!OAuth2AccessToken.TokenType.BEARER.equals(response.getAccessToken().getTokenType())) {
            throw new AuthException(HttpStatus.BAD_GATEWAY, "Provider returned an unsupported token type");
        }
        return response;
    }

    /** Whether the provider gave the token a lifetime. Without one, Spring Security makes up a one-second lifetime. */
    static boolean expires(OAuth2AccessTokenResponse response) {
        return response.getAdditionalParameters().containsKey(OAuth2ParameterNames.EXPIRES_IN);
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
