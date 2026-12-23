/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiProperties
 */

package io.github.natank25.backend.connectors.ai;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Where the internal AI service is, and how long a call to it may take. */
@Component
@ConfigurationProperties(prefix = "area.ai")
public class AiProperties {

    /** Address of the AI service. In Docker Compose, the service is {@code ai} on port 8000. */
    private String url = "http://ai:8000";

    /** Maximum time to connect to the AI service. */
    private Duration connectTimeout = Duration.ofSeconds(5);

    /** Maximum time to wait for an answer. A model can be slow, so this limit is larger. */
    private Duration readTimeout = Duration.ofSeconds(30);

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public Duration getReadTimeout() {
        return readTimeout;
    }

    public void setReadTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
    }
}
