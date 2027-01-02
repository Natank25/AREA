/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiGateway
 */

package io.github.natank25.backend.connectors.area.ai;

import io.github.natank25.backend.connectors.StepException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * The way of the AI Reactions to the AI service: first the cache, then the quota, then the call. An answer from
 * the cache does not use the quota.
 */
@Component
class AiGateway {

    private final AiClient client;
    private final AiCache cache;
    private final AiQuota quota;

    AiGateway(AiClient client, AiCache cache, AiQuota quota) {
        this.client = client;
        this.cache = cache;
        this.quota = quota;
    }

    Map<String, String> generate(UUID userId, String useCase, String text, List<String> keys) throws StepException {
        Objects.requireNonNull(userId, "An AI call belongs to a user");
        String key = AiCache.key(client.identity(), useCase, keys, text);
        Optional<Map<String, String>> cached = cache.find(userId, key);
        if (cached.isPresent() && cached.get().keySet().containsAll(keys)) {
            return cached.get();
        }
        quota.take(userId);
        Map<String, String> outputs = client.generate(useCase, text, keys);
        cache.put(userId, key, outputs);
        return outputs;
    }

    /** What the provider would receive. A dry run uses no cache and no quota, and calls no model. */
    Map<String, Object> dryRun(String useCase, String text, List<String> keys) throws StepException {
        return client.dryRun(useCase, text, keys);
    }
}
