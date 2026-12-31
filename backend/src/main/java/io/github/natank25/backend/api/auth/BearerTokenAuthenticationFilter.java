package io.github.natank25.backend.api.auth;

import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.AuthService;
import io.github.natank25.backend.auth.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authenticates a request that sends {@code Authorization: Bearer <token>} for an active session: the
 * authentication's principal is the {@link User} and its credentials the token. A missing or rejected token leaves the
 * request unauthenticated, so public routes still work; the reason a token was rejected is kept for the response that
 * a protected route then gets (see {@link #rejection}).
 *
 * <p>Not a bean: the security configuration adds it to its filter chain, and a {@code Filter} bean would also be
 * registered with the servlet container.
 */
public class BearerTokenAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final String REJECTION_ATTRIBUTE = BearerTokenAuthenticationFilter.class.getName() + ".REJECTION";

    // Looked up per request, so web slices that send no token need no AuthService bean.
    private final ObjectProvider<AuthService> authService;

    public BearerTokenAuthenticationFilter(ObjectProvider<AuthService> authService) {
        this.authService = authService;
    }

    /**
     * Why the request is not authenticated: the stored rejection of its token, such as an expired session or a
     * disabled account, or a missing token.
     */
    public static AuthException rejection(HttpServletRequest request) {
        return request.getAttribute(REJECTION_ATTRIBUTE) instanceof AuthException rejection
                ? rejection
                : new AuthException(
                        HttpStatus.UNAUTHORIZED, "error.auth.tokenRequired", "A valid Bearer token is required");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null
                && authorization.startsWith(BEARER_PREFIX)
                && authorization.length() > BEARER_PREFIX.length()) {
            String token = authorization.substring(BEARER_PREFIX.length());
            try {
                User user = authService.getObject().currentUser(token);
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, token, List.of()));
                SecurityContextHolder.setContext(context);
            } catch (AuthException rejection) {
                request.setAttribute(REJECTION_ATTRIBUTE, rejection);
            }
        }
        chain.doFilter(request, response);
    }
}
