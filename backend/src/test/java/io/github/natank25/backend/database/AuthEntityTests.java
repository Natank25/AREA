package io.github.natank25.backend.database;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.auth.OidcIdentity;
import io.github.natank25.backend.auth.OidcIdentityRepository;
import io.github.natank25.backend.auth.Session;
import io.github.natank25.backend.auth.SessionRepository;
import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.auth.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Saves and reloads the auth entities, so a mapping that does not match the schema fails here. */
class AuthEntityTests extends DatabaseTest {

    @Autowired
    private UserRepository users;

    @Autowired
    private OidcIdentityRepository oidcIdentities;

    @Autowired
    private SessionRepository sessions;

    @Test
    void accountEntitiesRoundTrip() {
        User user = new User("alice");
        user.setEmail("alice@example.com");
        user.setPasswordHash("hash");
        UUID userId = users.save(user).getId();
        oidcIdentities.save(new OidcIdentity(userId, "google", "sub-1"));
        sessions.save(new Session(userId, "token-hash", Instant.now().plus(1, ChronoUnit.DAYS)));
        reload();

        User loaded = users.findById(userId).orElseThrow();
        assertThat(loaded.getUsername()).isEqualTo("alice");
        assertThat(loaded.isAdmin()).isFalse();
        assertThat(loaded.getCreatedAt()).isNotNull();
        assertThat(oidcIdentities.findAll())
                .extracting(OidcIdentity::getSubject)
                .contains("sub-1");
        assertThat(sessions.findAll()).extracting(Session::getUserId).contains(userId);
    }
}
