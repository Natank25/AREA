package io.github.natank25.backend.database;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.auth.UserRepository;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import io.github.natank25.backend.connections.ConnectionStatus;
import io.github.natank25.backend.connections.OAuthAuthorizationState;
import io.github.natank25.backend.connections.OAuthAuthorizationStateRepository;
import io.github.natank25.backend.connections.ServiceConnection;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Saves and reloads the catalog and connections entities, so a mapping that does not match the schema fails here. */
class ConnectionEntityTests extends DatabaseTest {

    @Autowired
    private UserRepository users;

    @Autowired
    private CatalogServiceRepository services;

    @Autowired
    private ServiceConnectionRepository connections;

    @Autowired
    private OAuthAuthorizationStateRepository oauthStates;

    @Test
    void connectionRoundTripsTokensScopesAndStatus() {
        UUID userId = users.save(new User("connected")).getId();
        ServiceConnection connection = new ServiceConnection(userId, "google");
        connection.setAccessToken(new byte[] {1, 2, 3});
        connection.setScopes(List.of("gmail.send", "gmail.readonly"));
        connection.setStatus(ConnectionStatus.EXPIRED);
        UUID id = connections.save(connection).getId();
        reload();

        ServiceConnection loaded = connections.findById(id).orElseThrow();
        assertThat(loaded.getAccessToken()).containsExactly(1, 2, 3);
        assertThat(loaded.getScopes()).containsExactly("gmail.send", "gmail.readonly");
        assertThat(loaded.getStatus()).isEqualTo(ConnectionStatus.EXPIRED);
        assertThat(jdbc.queryForObject(
                        "SELECT status FROM connections.service_connections WHERE id = ?", String.class, id))
                .isEqualTo("expired");
        assertThat(services.findById("google").orElseThrow().isRequiresOauth()).isTrue();
    }

    @Test
    void oauthAuthorizationStateIsStoredAndCanBeConsumedOnce() {
        UUID userId = users.save(new User("oauth-state")).getId();
        String stateHash = "state-hash";
        oauthStates.save(new OAuthAuthorizationState(
                stateHash,
                userId,
                "google",
                new byte[] {1, 2, 3},
                Instant.now().plusSeconds(600),
                "area://oauth/done"));
        reload();

        OAuthAuthorizationState state =
                oauthStates.findByStateHashForUpdate(stateHash).orElseThrow();
        assertThat(state.getUserId()).isEqualTo(userId);
        assertThat(state.getServiceKey()).isEqualTo("google");
        assertThat(state.getCodeVerifier()).containsExactly(1, 2, 3);
        assertThat(state.getClientRedirectUri()).isEqualTo("area://oauth/done");

        oauthStates.delete(state);
        reload();
        assertThat(oauthStates.findByStateHashForUpdate(stateHash)).isEmpty();
    }
}
