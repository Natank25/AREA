package io.github.natank25.backend.api;

import io.github.natank25.backend.auth.AuthException;
import io.github.natank25.backend.auth.AuthService;
import io.github.natank25.backend.auth.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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

    @PostMapping(value = ApiRoutes.AUTH_REGISTER, consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Create and activate a local account")
    @ApiResponses({
        @ApiResponse(
                responseCode = "201",
                description = "Account created",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = UserResponse.class))),
        @ApiResponse(responseCode = "409", description = "Username is already taken")
    })
    public ResponseEntity<UserResponse> register(@Valid @RequestBody CredentialsRequest credentials) {
        User user = authService.register(credentials.username(), credentials.password());
        return ResponseEntity.status(HttpStatus.CREATED).body(UserResponse.from(user));
    }

    @PostMapping(
            value = ApiRoutes.AUTH_LOGIN,
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Sign in with a username and password")
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Signed in",
                content =
                        @Content(
                                mediaType = MediaType.APPLICATION_JSON_VALUE,
                                schema = @Schema(implementation = LoginResponse.class))),
        @ApiResponse(responseCode = "401", description = "Invalid username or password")
    })
    public LoginResponse login(@Valid @RequestBody CredentialsRequest credentials) {
        AuthService.LoginResult result = authService.login(credentials.username(), credentials.password());
        return new LoginResponse(result.token(), "Bearer", result.expiresAt(), UserResponse.from(result.user()));
    }

    @PostMapping(ApiRoutes.AUTH_LOGOUT)
    @Operation(summary = "Revoke the current authenticated session")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Session revoked"),
        @ApiResponse(responseCode = "401", description = "Missing, invalid or expired bearer token")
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

    public record CredentialsRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9_.-]{3,32}$")
            String username,

            @NotBlank @Size(min = 8, max = 72) String password) {}

    public record UserResponse(UUID id, String username) {

        private static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getUsername());
        }
    }

    public record LoginResponse(String accessToken, String tokenType, Instant expiresAt, UserResponse user) {}
}
