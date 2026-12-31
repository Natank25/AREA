package io.github.natank25.backend.api.auth;

import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.User;
import org.jspecify.annotations.NonNull;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Resolves {@link CurrentUser} and {@link BearerToken} parameters from the authentication that {@link
 * BearerTokenAuthenticationFilter} set up.
 */
class BearerAuthenticationArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return (parameter.hasParameterAnnotation(CurrentUser.class)
                        && User.class.isAssignableFrom(parameter.getParameterType()))
                || (parameter.hasParameterAnnotation(BearerToken.class)
                        && String.class.equals(parameter.getParameterType()));
    }

    @Override
    public Object resolveArgument(
            @NonNull MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            @NonNull NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // Protected routes are only reached with this authentication; this guards a route left public by mistake.
        if (authentication == null
                || !(authentication.getPrincipal() instanceof User user)
                || !(authentication.getCredentials() instanceof String token)) {
            throw new AuthException(
                    HttpStatus.UNAUTHORIZED, "error.auth.tokenRequired", "A valid Bearer token is required");
        }
        return parameter.hasParameterAnnotation(BearerToken.class) ? token : user;
    }
}
