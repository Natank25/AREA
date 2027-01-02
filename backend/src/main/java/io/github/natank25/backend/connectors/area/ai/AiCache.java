/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiCache
 */

package io.github.natank25.backend.connectors.area.ai;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps the answers of the AI service for each user in {@code ai.cache}. The same work (same provider, use case,
 * keys and text) gets the stored answer, with no second call. The text is not stored: only its hash.
 */
@Component
class AiCache {

    private static final JsonMapper JSON = JsonMapper.shared();
    private static final TypeReference<Map<String, String>> OUTPUTS = new TypeReference<>() {};

    private final JdbcTemplate jdbc;
    private final AiProperties properties;

    AiCache(JdbcTemplate jdbc, AiProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    /**
     * The key of one piece of work. A change of provider, model or prompt changes the identity, so an old answer
     * is not used again.
     */
    static String key(String identity, String useCase, List<String> keys, String text) {
        // The NUL character cannot be in the parts, so two different works never give the same joined value.
        String joined = String.join("\0", identity, useCase, String.join(",", keys), text);
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(joined.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Every Java runtime has SHA-256", exception);
        }
    }

    /** The stored answer, when it is younger than the cache duration. */
    Optional<Map<String, String>> find(UUID userId, String key) {
        List<String> rows = jdbc.queryForList(
                "SELECT outputs::text FROM ai.cache WHERE user_id = ? AND key = ?"
                        + " AND created_at > now() - make_interval(secs => ?)",
                String.class,
                userId,
                key,
                properties.getCacheTtl().toSeconds());
        return rows.stream().findFirst().map(outputs -> JSON.readValue(outputs, OUTPUTS));
    }

    /** Stores an answer, and removes the answers that are older than the cache duration. */
    void put(UUID userId, String key, Map<String, String> outputs) {
        jdbc.update(
                "INSERT INTO ai.cache (user_id, key, outputs) VALUES (?, ?, ?::jsonb)"
                        + " ON CONFLICT (user_id, key) DO UPDATE SET outputs = EXCLUDED.outputs, created_at = now()",
                userId,
                key,
                JSON.writeValueAsString(outputs));
        jdbc.update(
                "DELETE FROM ai.cache WHERE created_at <= now() - make_interval(secs => ?)",
                properties.getCacheTtl().toSeconds());
    }
}
