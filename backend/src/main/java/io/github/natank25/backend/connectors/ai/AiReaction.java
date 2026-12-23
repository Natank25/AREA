/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiReaction
 */

package io.github.natank25.backend.connectors.ai;

import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.util.List;
import java.util.Map;

/**
 * A Reaction that sends the text of its {@code text} parameter to one use case of the AI service, and publishes the
 * key of that use case. The subclasses give the use case, the key and the catalog definition.
 */
abstract class AiReaction implements ReactionRunner {

    private final AiClient client;
    private final String useCase;
    private final String outputKey;

    AiReaction(AiClient client, String useCase, String outputKey) {
        this.client = client;
        this.useCase = useCase;
        this.outputKey = outputKey;
    }

    /** The AI service changes nothing outside AREA, so a second run has no other effect. */
    @Override
    public boolean idempotent() {
        return true;
    }

    @Override
    public Map<String, Object> run(StepContext context) throws StepException {
        Object value = context.config().get("text");
        String text = value == null ? "" : value.toString().strip();
        if (text.isEmpty()) {
            throw StepException.permanent(typeKey() + " needs a 'text'");
        }
        Map<String, String> outputs = client.generate(useCase, text, List.of(outputKey));
        return Map.of(outputKey, outputs.get(outputKey));
    }
}
