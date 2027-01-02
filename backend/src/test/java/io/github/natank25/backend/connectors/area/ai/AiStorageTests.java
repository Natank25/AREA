/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiStorageTests
 */

package io.github.natank25.backend.connectors.area.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.natank25.backend.TestcontainersConfiguration;
import io.github.natank25.backend.connectors.StepException;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** The cache and the quota against the real schema of the migrations. */
@SpringBootTest(properties = "area.ai.daily-quota=2")
@ActiveProfiles("api")
@Import(TestcontainersConfiguration.class)
@Transactional
class AiStorageTests {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AiCache cache;

    @Autowired
    private AiQuota quota;

    @Autowired
    private AiProperties properties;

    private UUID user;

    @BeforeEach
    void createUser() {
        user = insertUser("ai-user");
    }

    @AfterEach
    void keepTheDefaultCacheDuration() {
        properties.setCacheTtl(java.time.Duration.ofDays(7));
    }

    @Test
    void aStoredAnswerIsFoundAgainForTheSameUserOnly() {
        cache.put(user, "a".repeat(64), Map.of("category", "urgent"));

        assertThat(cache.find(user, "a".repeat(64))).contains(Map.of("category", "urgent"));
        assertThat(cache.find(user, "b".repeat(64))).isEmpty();
        assertThat(cache.find(insertUser("other"), "a".repeat(64))).isEmpty();
    }

    @Test
    void anAnswerOlderThanTheCacheDurationIsNotUsed() {
        cache.put(user, "a".repeat(64), Map.of("category", "urgent"));
        jdbc.update("UPDATE ai.cache SET created_at = now() - interval '8 days' WHERE user_id = ?", user);

        assertThat(cache.find(user, "a".repeat(64))).isEmpty();
    }

    @Test
    void theCacheDoesNotHoldTheText() {
        cache.put(
                user,
                AiCache.key("{provider=deterministic}", "summarize", java.util.List.of("summary"), "secret"),
                Map.of("summary", "short"));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM ai.cache WHERE key::text LIKE '%secret%'", Long.class))
                .isZero();
    }

    @Test
    void theQuotaRefusesTheCallAfterTheLimitWithItsReason() throws StepException {
        quota.take(user);
        quota.take(user);

        assertThatThrownBy(() -> quota.take(user))
                .isInstanceOfSatisfying(
                        StepException.class,
                        failure -> assertThat(failure.isRetryable()).isFalse())
                .hasMessage("AI quota reached: 2 calls per day. It starts again at midnight UTC");
        quota.take(insertUser("other"));
    }

    @Test
    void deletingTheUserDeletesItsCacheAndItsCalls() throws StepException {
        cache.put(user, "a".repeat(64), Map.of("category", "urgent"));
        quota.take(user);

        jdbc.update("DELETE FROM auth.users WHERE id = ?", user);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM ai.cache WHERE user_id = ?", Long.class, user))
                .isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ai.daily_calls WHERE user_id = ?", Long.class, user))
                .isZero();
    }

    private UUID insertUser(String username) {
        return jdbc.queryForObject(
                "INSERT INTO auth.users (username, password_hash) VALUES (?, 'hash') RETURNING id",
                UUID.class,
                username + "-" + UUID.randomUUID().toString().substring(0, 8));
    }
}
