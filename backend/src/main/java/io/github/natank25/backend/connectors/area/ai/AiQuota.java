/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiQuota
 */

package io.github.natank25.backend.connectors.area.ai;

import io.github.natank25.backend.connectors.StepException;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Limits the calls to the AI service of each user per day (UTC), in {@code ai.daily_calls}. A call counts when it
 * starts, also when it fails later: a failure costs the provider time too.
 */
@Component
class AiQuota {

    private final JdbcTemplate jdbc;
    private final AiProperties properties;

    AiQuota(JdbcTemplate jdbc, AiProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    /**
     * Counts one call for the user. One statement reads and changes the count, so two workers cannot both take the
     * last call.
     *
     * @throws StepException permanent when the user already made all the calls of the day
     */
    void take(UUID userId) throws StepException {
        int limit = properties.getDailyQuota();
        boolean taken = !jdbc.queryForList(
                        "INSERT INTO ai.daily_calls (user_id, day, calls)"
                                + " VALUES (?, (now() AT TIME ZONE 'UTC')::date, 1)"
                                + " ON CONFLICT (user_id, day) DO UPDATE SET calls = ai.daily_calls.calls + 1"
                                + " WHERE ai.daily_calls.calls < ?"
                                + " RETURNING calls",
                        Integer.class,
                        userId,
                        limit)
                .isEmpty();
        if (!taken) {
            throw StepException.permanent(
                    "AI quota reached: " + limit + " calls per day. It starts again at midnight UTC");
        }
    }
}
