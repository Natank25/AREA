package io.github.natank25.backend.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;

class AccountSchemaTests extends DatabaseTest {

    @Test
    void appRoleCanWriteAccounts() {
        setRole("area_app");

        insertUser("alice");

        assertThat(count("SELECT count(*) FROM auth.users WHERE username = 'alice'"))
                .isEqualTo(1);
    }

    @Test
    void moduleRoleCannotWriteAnotherModulesTables() {
        setRole("workflow_rw");

        assertThatThrownBy(() -> insertUser("mallory"))
                .isInstanceOf(DataAccessException.class)
                .rootCause()
                .hasMessageContaining("permission denied");
    }

    @Test
    void moduleRoleCanWriteItsOwnTables() {
        UUID userId = insertUser("owner");
        setRole("connections_rw");

        jdbc.update("INSERT INTO connections.service_connections (user_id, service_key) VALUES (?, 'google')", userId);

        assertThat(count("SELECT count(*) FROM connections.service_connections WHERE user_id = ?", userId))
                .isEqualTo(1);
    }

    @Test
    void usernamesAreUniqueIgnoringCase() {
        insertUser("Bob");

        assertThatThrownBy(() -> insertUser("bob")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void invalidUsernameIsRejected() {
        assertThatThrownBy(() -> insertUser("a b")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void oidcIdentityIsLinkedToOneUserOnly() {
        UUID first = insertUser("first");
        UUID second = insertUser("second");
        String sql = "INSERT INTO auth.oidc_identities (user_id, provider, subject) VALUES (?, 'google', 'sub-1')";
        jdbc.update(sql, first);

        assertThatThrownBy(() -> jdbc.update(sql, second)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void initialServicesAreSeeded() {
        assertThat(jdbc.queryForList("SELECT key FROM catalog.services", String.class))
                .contains("timer", "area", "google");
    }

    @Test
    void userHasAtMostOneConnectionPerService() {
        UUID userId = insertUser("connected");
        String sql = "INSERT INTO connections.service_connections (user_id, service_key) VALUES (?, 'google')";
        jdbc.update(sql, userId);

        assertThatThrownBy(() -> jdbc.update(sql, userId)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void connectionToUnknownServiceIsRejected() {
        UUID userId = insertUser("unknown");

        assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO connections.service_connections (user_id, service_key) VALUES (?, 'nope')",
                        userId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
