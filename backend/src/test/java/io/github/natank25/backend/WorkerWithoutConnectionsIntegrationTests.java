package io.github.natank25.backend;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.connections.ConnectionOAuthClients;
import io.github.natank25.backend.connections.ConnectionTokens;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

/** The worker starts without any connection setting; Docker Compose passes the missing ones as empty values. */
@SpringBootTest(
        properties = {
            "area.public-url=",
            "area.connections.encryption-key=",
            "area.connections.oauth.google.client-id=",
            "area.connections.oauth.google.client-secret="
        })
@ActiveProfiles("worker")
@Import(TestcontainersConfiguration.class)
@DirtiesContext // closes the worker, so it does not take the jobs of later tests
class WorkerWithoutConnectionsIntegrationTests {

    @Autowired
    private ConnectionTokens tokens;

    @Autowired
    private ConnectionOAuthClients clients;

    @Test
    void startsWithoutAnyOAuthClient() {
        assertThat(tokens).isNotNull();
        assertThat(clients.find("google")).isEmpty();
    }
}
