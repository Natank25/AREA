package io.github.natank25.backend.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("api")
public class AuthService {

    private static final Duration SESSION_LIFETIME = Duration.ofDays(30);
    private static final Duration OIDC_LOGIN_CODE_LIFETIME = Duration.ofSeconds(60);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final OidcIdentityRepository oidcIdentityRepository;
    private final OidcLoginCodeRepository oidcLoginCodeRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(
            UserRepository userRepository,
            SessionRepository sessionRepository,
            OidcIdentityRepository oidcIdentityRepository,
            OidcLoginCodeRepository oidcLoginCodeRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.oidcIdentityRepository = oidcIdentityRepository;
        this.oidcLoginCodeRepository = oidcLoginCodeRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User register(String username, String password) {
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new AuthException(HttpStatus.CONFLICT, "error.auth.usernameTaken", "Username is already taken");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST, "error.auth.passwordTooLong", "Password must not exceed 72 UTF-8 bytes");
        }
        User user = new User(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setConfirmedAt(Instant.now());
        return userRepository.saveAndFlush(user);
    }

    @Transactional
    public LoginResult login(String username, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new AuthException(
                    HttpStatus.UNAUTHORIZED, "error.auth.invalidCredentials", "Invalid username or password");
        }
        User user = userRepository.findByUsernameIgnoreCase(username).orElse(null);
        if (user == null
                || user.getPasswordHash() == null
                || user.getConfirmedAt() == null
                || user.getDisabledAt() != null
                || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new AuthException(
                    HttpStatus.UNAUTHORIZED, "error.auth.invalidCredentials", "Invalid username or password");
        }

        Instant expiresAt = Instant.now().plus(SESSION_LIFETIME);
        String token = newSessionToken();
        sessionRepository.save(new Session(user.getId(), hashToken(token), expiresAt));
        return new LoginResult(user, token, expiresAt);
    }

    /**
     * Signs in the account linked to an OIDC identity, creating it on first sign-in, and returns a one-time code for
     * the client to exchange for a session with {@link #exchangeOidcLoginCode(String)}.
     */
    @Transactional
    public String issueOidcLoginCode(String provider, String subject) {
        OidcIdentity identity = oidcIdentityRepository
                .findByProviderAndSubject(provider, subject)
                .orElse(null);
        User user;
        if (identity == null) {
            user = new User(
                    "oidc_" + UUID.randomUUID().toString().replace("-", "").substring(0, 26));
            user.setConfirmedAt(Instant.now());
            user = userRepository.saveAndFlush(user);
            oidcIdentityRepository.saveAndFlush(new OidcIdentity(user.getId(), provider, subject));
        } else {
            user = userRepository
                    .findById(identity.getUserId())
                    .orElseThrow(() -> new IllegalStateException("OIDC identity has no linked account"));
        }
        if (user.getDisabledAt() != null) {
            throw new AuthException(HttpStatus.FORBIDDEN, "error.auth.accountDisabled", "This account is disabled");
        }
        oidcLoginCodeRepository.deleteAllByExpiresAtBefore(Instant.now());
        String code = newSessionToken();
        oidcLoginCodeRepository.save(
                new OidcLoginCode(hashToken(code), user.getId(), Instant.now().plus(OIDC_LOGIN_CODE_LIFETIME)));
        return code;
    }

    /** Consumes a code from {@link #issueOidcLoginCode(String, String)} and creates the session it stands for. */
    @Transactional
    public LoginResult exchangeOidcLoginCode(String code) {
        OidcLoginCode loginCode = oidcLoginCodeRepository
                .findByCodeHashForUpdate(hashToken(code))
                .orElseThrow(() -> new AuthException(
                        HttpStatus.BAD_REQUEST, "error.auth.invalidSignInCode", "Invalid or expired sign-in code"));
        oidcLoginCodeRepository.delete(loginCode);
        if (!loginCode.getExpiresAt().isAfter(Instant.now())) {
            throw new AuthException(
                    HttpStatus.BAD_REQUEST, "error.auth.invalidSignInCode", "Invalid or expired sign-in code");
        }
        User user = userRepository
                .findById(loginCode.getUserId())
                .orElseThrow(() -> new AuthException(
                        HttpStatus.BAD_REQUEST, "error.auth.invalidSignInCode", "Invalid or expired sign-in code"));
        if (user.getDisabledAt() != null) {
            throw new AuthException(HttpStatus.FORBIDDEN, "error.auth.accountDisabled", "This account is disabled");
        }
        return createSession(user);
    }

    @Transactional
    public void logout(String token) {
        findActiveSession(token).setRevokedAt(Instant.now());
    }

    @Transactional(readOnly = true)
    public User currentUser(String token) {
        Session session = findActiveSession(token);
        User user = userRepository
                .findById(session.getUserId())
                .orElseThrow(() -> new IllegalStateException("Session has no linked account"));
        if (user.getDisabledAt() != null) {
            throw new AuthException(HttpStatus.FORBIDDEN, "error.auth.accountDisabled", "This account is disabled");
        }
        return user;
    }

    private Session findActiveSession(String token) {
        Session session = sessionRepository
                .findByTokenHash(hashToken(token))
                .orElseThrow(() -> new AuthException(
                        HttpStatus.UNAUTHORIZED, "error.auth.invalidSession", "Invalid or expired session"));
        if (session.getRevokedAt() != null || !session.getExpiresAt().isAfter(Instant.now())) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "error.auth.invalidSession", "Invalid or expired session");
        }
        return session;
    }

    private static String newSessionToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private LoginResult createSession(User user) {
        Instant expiresAt = Instant.now().plus(SESSION_LIFETIME);
        String token = newSessionToken();
        sessionRepository.save(new Session(user.getId(), hashToken(token), expiresAt));
        return new LoginResult(user, token, expiresAt);
    }

    private static String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    public record LoginResult(User user, String token, Instant expiresAt) {}
}
