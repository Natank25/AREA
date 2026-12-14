package io.github.natank25.backend.api;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.TestcontainersConfiguration;
import io.github.natank25.backend.auth.AuthService;
import io.github.natank25.backend.auth.UserRepository;
import io.github.natank25.backend.notification.NotificationService;
import io.github.natank25.backend.notification.NotificationView;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The {@code /notifications} routes, against a running server and a real database. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "management.server.port=0",
            "area.clients.redirect-uris=https://app.example.test/oauth/done,area://oauth/done",
            // Test-only key: 32 zero bytes, Base64-encoded.
            "area.connections.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
        })
@ActiveProfiles("api")
@Import(TestcontainersConfiguration.class)
class NotificationsApiTests {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository users;

    @Autowired
    private NotificationService notifications;

    @Autowired
    private Environment environment;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    private final List<UUID> createdUsers = new ArrayList<>();

    private Account owner;

    private Account other;

    @BeforeEach
    void signIn() {
        owner = account("notif-owner-");
        other = account("notif-other-");
    }

    @AfterEach
    void deleteUsers() {
        users.deleteAllById(createdUsers);
    }

    @Test
    void listsOnlyTheOwnersNotificationsNewestFirstAndPaginated() throws Exception {
        notify(owner, "first", "body");
        notify(owner, "second", null);
        notify(owner, "third", null);
        notify(other, "not mine", null);

        HttpResponse<String> response = send("GET", "/notifications?page=0&size=2", owner);
        JsonNode page = json(response);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Cache-Control")).contains("no-store");
        assertThat(page.get("page").asInt()).isZero();
        assertThat(page.get("size").asInt()).isEqualTo(2);
        assertThat(page.get("totalElements").asLong()).isEqualTo(3);
        assertThat(page.get("totalPages").asInt()).isEqualTo(2);
        assertThat(page.get("notifications").size()).isEqualTo(2);

        List<JsonNode> all = new ArrayList<>();
        json(send("GET", "/notifications?size=100", owner)).get("notifications").forEach(all::add);
        assertThat(all)
                .extracting(node -> node.get("title").asString())
                .containsExactlyInAnyOrder("first", "second", "third");
        for (int i = 1; i < all.size(); i++) {
            assertThat(Instant.parse(all.get(i - 1).get("createdAt").asString()))
                    .isAfterOrEqualTo(Instant.parse(all.get(i).get("createdAt").asString()));
        }
        JsonNode first = all.stream()
                .filter(node -> node.get("title").asString().equals("first"))
                .findFirst()
                .orElseThrow();
        assertThat(first.get("body").asString()).isEqualTo("body");
        assertThat(first.get("readAt").isNull()).isTrue();
        assertThat(first.get("executionId").isNull()).isTrue();
    }

    @Test
    void unreadFilterAndCountFollowReads() throws Exception {
        NotificationView read = notify(owner, "read", null);
        notify(owner, "unread", null);
        assertThat(unreadCount(owner)).isEqualTo(2);

        HttpResponse<String> marked = send("POST", "/notifications/" + read.id() + "/read", owner);

        assertThat(marked.statusCode()).isEqualTo(200);
        String readAt = json(marked).get("readAt").asString();
        assertThat(readAt).isNotBlank();
        assertThat(unreadCount(owner)).isEqualTo(1);
        JsonNode unread = json(send("GET", "/notifications?unread=true", owner)).get("notifications");
        assertThat(unread.size()).isEqualTo(1);
        assertThat(unread.get(0).get("title").asString()).isEqualTo("unread");

        HttpResponse<String> again = send("POST", "/notifications/" + read.id() + "/read", owner);
        assertThat(again.statusCode()).isEqualTo(200);
        assertThat(json(again).get("readAt").asString()).isEqualTo(readAt);
        assertThat(unreadCount(owner)).isEqualTo(1);
    }

    @Test
    void readAllMarksOnlyTheOwnersUnreadNotifications() throws Exception {
        notify(owner, "one", null);
        notify(owner, "two", null);
        notify(other, "not mine", null);

        HttpResponse<String> response = send("POST", "/notifications/read-all", owner);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).get("updated").asInt()).isEqualTo(2);
        assertThat(unreadCount(owner)).isZero();
        assertThat(unreadCount(other)).isEqualTo(1);
        assertThat(json(send("POST", "/notifications/read-all", owner))
                        .get("updated")
                        .asInt())
                .isZero();
    }

    @Test
    void deleteRemovesTheNotification() throws Exception {
        NotificationView notification = notify(owner, "gone", null);

        assertThat(send("DELETE", "/notifications/" + notification.id(), owner).statusCode())
                .isEqualTo(204);
        assertThat(json(send("GET", "/notifications", owner))
                        .get("totalElements")
                        .asLong())
                .isZero();
        assertThat(send("DELETE", "/notifications/" + notification.id(), owner).statusCode())
                .isEqualTo(404);
    }

    @Test
    void anotherUsersNotificationIsNotFound() throws Exception {
        NotificationView notification = notify(owner, "private", null);

        for (String method : List.of("POST", "DELETE")) {
            String path = "/notifications/" + notification.id() + ("POST".equals(method) ? "/read" : "");
            HttpResponse<String> response = send(method, path, other);
            assertThat(response.statusCode()).as(method).isEqualTo(404);
            assertThat(response.headers().firstValue("Content-Type"))
                    .as(method)
                    .hasValueSatisfying(type -> assertThat(type).startsWith("application/problem+json"));
        }
        assertThat(unreadCount(owner)).isEqualTo(1);
        assertThat(json(send("GET", "/notifications", owner))
                        .get("totalElements")
                        .asLong())
                .isEqualTo(1);
    }

    @Test
    void invalidPaginationIsABadRequest() throws Exception {
        for (String query : List.of("page=-1", "size=0", "size=101", "page=abc")) {
            HttpResponse<String> response = send("GET", "/notifications?" + query, owner);
            assertThat(response.statusCode()).as(query).isEqualTo(400);
            assertThat(response.headers().firstValue("Content-Type"))
                    .as(query)
                    .hasValueSatisfying(type -> assertThat(type).startsWith("application/problem+json"));
        }
    }

    private Account account(String prefix) {
        String username = prefix + UUID.randomUUID().toString().substring(0, 8);
        UUID id = authService.register(username, PASSWORD).getId();
        createdUsers.add(id);
        return new Account(id, authService.login(username, PASSWORD).token());
    }

    private NotificationView notify(Account account, String title, String body) {
        return notifications.create(account.id(), null, null, title, body);
    }

    private long unreadCount(Account account) throws Exception {
        HttpResponse<String> response = send("GET", "/notifications/unread-count", account);
        assertThat(response.statusCode()).isEqualTo(200);
        return json(response).get("count").asLong();
    }

    private HttpResponse<String> send(String method, String path, Account account) throws Exception {
        URI uri = URI.create("http://localhost:" + environment.getProperty("local.server.port") + "/api/v1" + path);
        return httpClient.send(
                HttpRequest.newBuilder(uri)
                        .header("Authorization", "Bearer " + account.token())
                        .method(method, HttpRequest.BodyPublishers.noBody())
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static JsonNode json(HttpResponse<String> response) {
        return JsonMapper.shared().readTree(response.body());
    }

    private record Account(UUID id, String token) {}
}
