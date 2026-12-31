package io.github.natank25.backend.api.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.AuthService;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;
import tools.jackson.databind.json.JsonMapper;

class OidcLoginHandlersTests {

    private static final String CLIENT = "area://oauth/done";

    private final AuthService authService = mock(AuthService.class);
    // No translation: the handlers give the English texts of the code.
    private final StaticMessageSource messages = new StaticMessageSource();
    private final OidcLoginSuccessHandler successHandler =
            new OidcLoginSuccessHandler(authService, JsonMapper.shared(), messages, new AcceptHeaderLocaleResolver());
    private final OidcLoginFailureHandler failureHandler =
            new OidcLoginFailureHandler(JsonMapper.shared(), messages, new AcceptHeaderLocaleResolver());

    @Test
    void successSendsTheClientAOneTimeCodeAndNeverTheAccessToken() throws Exception {
        when(authService.issueOidcLoginCode("google", "subject-1")).thenReturn("one-time-code");
        MockHttpServletRequest request = requestStartedFrom(CLIENT);
        MockHttpServletResponse response = new MockHttpServletResponse();

        successHandler.onAuthenticationSuccess(request, response, authentication("google", "subject-1"));

        assertThat(response.getStatus()).isEqualTo(302);
        assertThat(response.getRedirectedUrl()).isEqualTo(CLIENT + "?code=one-time-code");
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(response.getContentAsString()).isEmpty();
        assertThat(request.getSession().getAttribute(OidcAuthController.CLIENT_REDIRECT_URI_SESSION_ATTRIBUTE))
                .isNull();
    }

    @Test
    void disabledAccountIsSentBackWithAnError() throws Exception {
        when(authService.issueOidcLoginCode("google", "subject-1"))
                .thenThrow(new AuthException(
                        HttpStatus.FORBIDDEN, "error.auth.accountDisabled", "This account is disabled"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        successHandler.onAuthenticationSuccess(
                requestStartedFrom(CLIENT), response, authentication("google", "subject-1"));

        assertThat(response.getRedirectedUrl()).isEqualTo(CLIENT + "?error=account_disabled");
    }

    @Test
    void successWithoutAClientIsRejectedInsteadOfIssuingACode() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        successHandler.onAuthenticationSuccess(
                new MockHttpServletRequest(), response, authentication("google", "subject-1"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("not started from a client");
        org.mockito.Mockito.verifyNoInteractions(authService);
    }

    @Test
    void failureSendsTheClientAnError() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        failureHandler.onAuthenticationFailure(
                requestStartedFrom(CLIENT), response, new BadCredentialsException("rejected"));

        assertThat(response.getRedirectedUrl()).isEqualTo(CLIENT + "?error=access_denied");
    }

    @Test
    void failureWithoutAClientIsInFrenchWhenTheClientAsksForFrench() throws Exception {
        ResourceBundleMessageSource frenchMessages = new ResourceBundleMessageSource();
        frenchMessages.setBasename("messages");
        frenchMessages.setDefaultEncoding("UTF-8");
        frenchMessages.setAlwaysUseMessageFormat(true);
        OidcLoginFailureHandler handler =
                new OidcLoginFailureHandler(JsonMapper.shared(), frenchMessages, new AcceptHeaderLocaleResolver());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Accept-Language", "fr");
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationFailure(request, response, new BadCredentialsException("rejected"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("Non authentifié").contains("La connexion OIDC a échoué");
    }

    @Test
    void failureWithoutAClientStillAnswersWithAProblem() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        failureHandler.onAuthenticationFailure(
                new MockHttpServletRequest(), response, new BadCredentialsException("rejected"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("OIDC sign-in failed");
    }

    private static MockHttpServletRequest requestStartedFrom(String clientRedirectUri) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession().setAttribute(OidcAuthController.CLIENT_REDIRECT_URI_SESSION_ATTRIBUTE, clientRedirectUri);
        return request;
    }

    private static OAuth2AuthenticationToken authentication(String provider, String subject) {
        OidcIdToken idToken =
                new OidcIdToken("id-token", Instant.now(), Instant.now().plusSeconds(60), Map.of("sub", subject));
        DefaultOidcUser user = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("OIDC_USER")), idToken);
        return new OAuth2AuthenticationToken(user, user.getAuthorities(), provider);
    }
}
