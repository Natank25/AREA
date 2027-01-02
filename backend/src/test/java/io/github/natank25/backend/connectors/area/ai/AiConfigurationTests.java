/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiConfigurationTests
 */

package io.github.natank25.backend.connectors.area.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import io.github.natank25.backend.connectors.StepException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class AiConfigurationTests {

    private final List<String> upgradeHeaders = new CopyOnWriteArrayList<>();
    private HttpServer server;

    @BeforeEach
    void startAFakeAiService() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/generate", exchange -> {
            String upgrade = exchange.getRequestHeaders().getFirst("Upgrade");
            upgradeHeaders.add(upgrade == null ? "none" : upgrade);
            exchange.getRequestBody().readAllBytes();
            byte[] body =
                    "{\"outputs\": {\"category\": \"urgent\"}, \"provider\": \"deterministic\", \"request\": null}"
                            .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopTheFakeAiService() {
        server.stop(0);
    }

    @Test
    void theAiClientSpeaksHttpOneAndAsksForNoUpgrade() throws StepException {
        AiProperties properties = new AiProperties();
        properties.setUrl("http://127.0.0.1:" + server.getAddress().getPort());

        AiClient client = new AiConfiguration().aiClient(properties, RestClient.builder());

        assertThat(client.generate("classify", "The server is down", List.of("category")))
                .containsEntry("category", "urgent");
        assertThat(upgradeHeaders).containsExactly("none");
    }
}
