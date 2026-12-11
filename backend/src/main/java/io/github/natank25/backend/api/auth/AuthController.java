package io.github.natank25.backend.api.auth;

import io.github.natank25.backend.api.config.ApiRoutes;
import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.AuthService;
import io.github.natank25.backend.auth.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("api")
public class AuthController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping(
            value = ApiRoutes.AUTH_REGISTER,
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Create a local account",
            description = """
                Creates and immediately activates an account. Usernames are case-insensitive,
                3–32 characters, and may contain letters, digits, `.`, `_` or `-`.
                Passwords must contain 8–72 characters and no more than 72 UTF-8 bytes.
                The response contains only the account ID and username; it never includes the password or its hash.
                """,
            tags = "Authentication",
            requestBody =
                    @io.swagger.v3.oas.annotations.parameters.RequestBody(
                            required = true,
                            description = "Credentials for the new account.",
                            content =
                                    @Content(
                                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                                            schema = @Schema(implementation = CredentialsRequest.class),
                                            examples = @ExampleObject(name = "New account", value = """
                                                {
                                                  "username": "alex_dev",
                                                  "password": "correct-horse-battery"
                                                }
                                                """))))
    @ApiResponses({
        @ApiResponse(
                responseCode = "201",
                description = "Account created",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = UserResponse.class),
                                examples = @ExampleObject(name = "Created account", value = """
                                    {
                                      "id": "8b4eaf74-67aa-4ba7-964b-f7eb91bf7d10",
                                      "username": "alex_dev"
                                    }
                                    """))),
        @ApiResponse(
                responseCode = "400",
                description = "Invalid username or password",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                examples = @ExampleObject(value = """
                                    {
                                      "type": "about:blank",
                                      "title": "Validation failed",
                                      "status": 400,
                                      "detail": "Request validation failed",
                                      "errors": [
                                        {
                                          "field": "password",
                                          "message": "size must be between 8 and 72"
                                        }
                                      ]
                                    }
                                    """))),
        @ApiResponse(
                responseCode = "409",
                description = "A username with the same spelling, ignoring case, already exists",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                examples = @ExampleObject(value = """
                                    {
                                      "type": "about:blank",
                                      "title": "Conflict",
                                      "status": 409,
                                      "detail": "Username is already taken"
                                    }
                                    """)))
    })
    public ResponseEntity<UserResponse> register(@Valid @RequestBody CredentialsRequest credentials) {
        User user = authService.register(credentials.username(), credentials.password());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
    }

    @PostMapping(
            value = ApiRoutes.AUTH_LOGIN,
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Sign in with a username and password",
            description = """
                Verifies a local account and creates a 30-day session.
                The opaque access token is returned once; only its SHA-256 hash is stored.
                Use it as `Authorization: Bearer <accessToken>` for authenticated operations.
                Invalid usernames and passwords produce the same response.
                """,
            tags = "Authentication",
            requestBody =
                    @io.swagger.v3.oas.annotations.parameters.RequestBody(
                            required = true,
                            description = "Account credentials.",
                            content =
                                    @Content(
                                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                                            schema = @Schema(implementation = CredentialsRequest.class),
                                            examples = @ExampleObject(name = "Sign in", value = """
                                                {
                                                  "username": "alex_dev",
                                                  "password": "correct-horse-battery"
                                                }
                                                """))))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Signed in",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = LoginResponse.class),
                                examples = @ExampleObject(name = "Authenticated session", value = """
                                    {
                                      "accessToken": "opaque-example-token-not-valid",
                                      "tokenType": "Bearer",
                                      "expiresAt": "2026-12-31T12:00:00Z",
                                      "user": {
                                        "id": "8b4eaf74-67aa-4ba7-964b-f7eb91bf7d10",
                                        "username": "alex_dev"
                                      }
                                    }
                                    """))),
        @ApiResponse(
                responseCode = "400",
                description = "Invalid request format or credentials",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                examples = @ExampleObject(value = """
                                    {
                                      "type": "about:blank",
                                      "title": "Validation failed",
                                      "status": 400,
                                      "detail": "Request validation failed",
                                      "errors": [
                                        {
                                          "field": "username",
                                          "message": "must match the required format"
                                        }
                                      ]
                                    }
                                    """))),
        @ApiResponse(
                responseCode = "401",
                description = "Credentials are incorrect, account is disabled, or password is not set",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                examples = @ExampleObject(value = """
                                    {
                                      "type": "about:blank",
                                      "title": "Unauthorized",
                                      "status": 401,
                                      "detail": "Invalid username or password"
                                    }
                                    """)))
    })
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody CredentialsRequest credentials) {
        AuthService.LoginResult result = authService.login(credentials.username(), credentials.password());
        LoginResponse body =
                new LoginResponse(result.token(), "Bearer", result.expiresAt(), UserResponse.from(result.user()));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .body(body);
    }

    @GetMapping(value = ApiRoutes.ME, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Get the current account",
            description = """
                Returns the basic public information for the account associated with the
                supplied active AREA access token. Passwords, email addresses and session
                details are not included. The response is not cached.
                """,
            tags = "Authentication",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Current account",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = UserResponse.class),
                                examples = @ExampleObject(name = "Current account", value = """
                                    {
                                      "id": "8b4eaf74-67aa-4ba7-964b-f7eb91bf7d10",
                                      "username": "alex_dev"
                                    }
                                    """))),
        @ApiResponse(
                responseCode = "401",
                description = "Missing, invalid, expired or revoked access token",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                examples = @ExampleObject(value = """
                                    {
                                      "type": "about:blank",
                                      "title": "Unauthorized",
                                      "status": 401,
                                      "detail": "Invalid or expired session"
                                    }
                                    """))),
        @ApiResponse(
                responseCode = "403",
                description = "The account is disabled",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                examples = @ExampleObject(value = """
                                    {
                                      "type": "about:blank",
                                      "title": "Forbidden",
                                      "status": 403,
                                      "detail": "This account is disabled"
                                    }
                                    """)))
    })
    public ResponseEntity<UserResponse> me(
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        if (authorization == null
                || !authorization.startsWith(BEARER_PREFIX)
                || authorization.length() == BEARER_PREFIX.length()) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "A valid ****** is required");
        }
        User user = authService.currentUser(authorization.substring(BEARER_PREFIX.length()));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Pragma", "no-cache")
                .body(UserResponse.from(user));
    }

    @PostMapping(ApiRoutes.AUTH_LOGOUT)
    @Operation(
            summary = "Sign out and revoke the current session",
            description = """
                Revokes the session identified by the supplied access token.
                Send the token returned by login using the `Bearer` authorization scheme.
                A token that is missing, expired or already revoked is rejected.
                """,
            tags = "Authentication",
            security = @SecurityRequirement(name = "bearerAuth"))
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Session revoked"),
        @ApiResponse(
                responseCode = "401",
                description = "Missing, invalid, expired or previously revoked access token",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                                examples = @ExampleObject(value = """
                                    {
                                      "type": "about:blank",
                                      "title": "Unauthorized",
                                      "status": 401,
                                      "detail": "Invalid or expired session"
                                    }
                                    """)))
    })
    public ResponseEntity<Void> logout(@RequestHeader(name = "Authorization", required = false) String authorization) {
        if (authorization == null
                || !authorization.startsWith(BEARER_PREFIX)
                || authorization.length() == BEARER_PREFIX.length()) {
            throw new AuthException(HttpStatus.UNAUTHORIZED, "A valid Bearer token is required");
        }
        authService.logout(authorization.substring(BEARER_PREFIX.length()));
        return ResponseEntity.noContent().build();
    }

    @Schema(description = "Username and password used to register or authenticate a local account")
    public record CredentialsRequest(
            @Schema(
                    description =
                            "Unique username; case-insensitive, 3–32 characters from letters, digits, `.`, `_` and"
                                    + " `-`.",
                    example = "alex_dev",
                    minLength = 3,
                    maxLength = 32,
                    requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank
            @Pattern(regexp = "^[A-Za-z0-9_.-]{3,32}$")
            String username,

            @Schema(
                    description = "Account password; 8–72 characters and at most 72 UTF-8 bytes.",
                    example = "correct-horse-battery",
                    minLength = 8,
                    maxLength = 72,
                    format = "password",
                    requiredMode = Schema.RequiredMode.REQUIRED)
            @NotBlank
            @Size(min = 8, max = 72)
            String password) {}

    @Schema(description = "Public account fields returned after registration or sign-in")
    public record UserResponse(
            @Schema(
                    description = "Unique account identifier",
                    example = "8b4eaf74-67aa-4ba7-964b-f7eb91bf7d10",
                    requiredMode = Schema.RequiredMode.REQUIRED)
            UUID id,

            @Schema(description = "Account username", example = "alex_dev", requiredMode = Schema.RequiredMode.REQUIRED)
            String username) {

        private static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getUsername());
        }
    }

    @Schema(description = "Bearer access token and account returned after successful sign-in")
    public record LoginResponse(
            @Schema(
                    description = "Opaque access token; shown only once at login",
                    example = "opaque-example-token-not-valid")
            String accessToken,

            @Schema(description = "Authorization scheme to use with the access token", example = "Bearer")
            String tokenType,

            @Schema(description = "Session expiration time in UTC", example = "2026-12-31T12:00:00Z")
            Instant expiresAt,

            UserResponse user) {}
}
