/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiProperties
 */

package io.github.natank25.backend.connectors.area.ai;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Where the internal AI service is. Set {@code AREA_AI_URL} to change it, for example outside Docker Compose. */
@Component
@ConfigurationProperties(prefix = "area.ai")
public class AiProperties {

    /** Address of the AI service. In Docker Compose, the service is {@code ai} on port 8000. */
    private String url = "http://ai:8000";

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }
}
