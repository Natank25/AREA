package io.github.natank25.backend.api.auth;

import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.AuthService;
import io.github.natank25.backend.auth.User;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Resolves {@link CurrentUser} and {@link BearerToken} parameters from the {@code Authorization} header. */
class BearerAuthenticationArgumentResolver implements HandlerMethodArgumentResolver {

    private static final String BEARER_PREFIX = "Bearer ";

    private final ObjectProvider<AuthService> authService;

    BearerAuthenticationArgumentResolver(ObjectProvider<AuthService> authService) {
        this.authService = authService;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return (parameter.hasParameterAnnotation(CurrentUser.class)
                        && User.class.isAssignableFrom(parameter.getParameterType()))
                || (parameter.hasParameterAnnotation(BearerToken.class)
                        && String.class.equals(parameter.getParameterType()));
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory) {
        String token = bearerToken(webRequest.getHeader(HttpHeaders.AUTHORIZATION));
        return parameter.hasParameterAnnotation(BearerToken.class)
                ? token
                : authService.getObject().currentUser(token);
    }

    private static String bearerToken(String authorization) {
        if (authorization == null
                || !authorization.startsWith(BEARER_PREFIX)
                || authorization.length() == BEARER_PREFIX.length()) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "A valid Bearer token is required");
        }
        return authorization.substring(BEARER_PREFIX.length());
    }
}
