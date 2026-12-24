/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiService
 */

package io.github.natank25.backend.connectors.ai;

import io.github.natank25.backend.connectors.ConnectorService;
import org.springframework.stereotype.Component;

/**
 * The {@code ai} service of the catalog. Its Reactions call the internal AI service (folder {@code ai/} of the
 * repository), which needs no user connection.
 */
@Component
public class AiService implements ConnectorService {

    public static final String KEY = "ai";

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String name() {
        return "AI";
    }

    @Override
    public String description() {
        return "Text processing with a language model, or with fixed rules when no model is configured.";
    }
}
