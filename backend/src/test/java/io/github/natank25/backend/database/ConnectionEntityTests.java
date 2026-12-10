package io.github.natank25.backend.database;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.auth.User;
import io.github.natank25.backend.auth.UserRepository;
import io.github.natank25.backend.catalog.CatalogServiceRepository;
import io.github.natank25.backend.connections.ConnectionStatus;
import io.github.natank25.backend.connections.ServiceConnection;
import io.github.natank25.backend.connections.ServiceConnectionRepository;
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
}
