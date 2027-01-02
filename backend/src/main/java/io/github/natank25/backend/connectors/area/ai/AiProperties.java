/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiProperties
 */

package io.github.natank25.backend.connectors.area.ai;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Where the internal AI service is. Set {@code AREA_AI_URL} to change it, for example outside Docker Compose. */
@Component
@ConfigurationProperties(prefix = "area.ai")
public class AiProperties {

    /** Address of the AI service. In Docker Compose, the service is {@code ai} on port 8000. */
    private String url = "http://ai:8000";

    /** How long an answer stays in the cache. Set {@code AREA_AI_CACHE_TTL}, for example {@code P1D}. */
    private Duration cacheTtl = Duration.ofDays(7);

    /** Calls to the AI service that one user may make in one day (UTC). Set {@code AREA_AI_DAILY_QUOTA}. */
    private int dailyQuota = 50;

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public Duration getCacheTtl() {
        return cacheTtl;
    }

    public void setCacheTtl(Duration cacheTtl) {
        if (cacheTtl == null || cacheTtl.isNegative() || cacheTtl.isZero()) {
            throw new IllegalArgumentException("area.ai.cache-ttl must be positive");
        }
        this.cacheTtl = cacheTtl;
    }

    public int getDailyQuota() {
        return dailyQuota;
    }

    public void setDailyQuota(int dailyQuota) {
        if (dailyQuota < 1) {
            throw new IllegalArgumentException("area.ai.daily-quota must be at least 1");
        }
        this.dailyQuota = dailyQuota;
    }
}
