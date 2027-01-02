/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** AiReaction
 */

package io.github.natank25.backend.connectors.area.ai;

import io.github.natank25.backend.connectors.DryRunnable;
import io.github.natank25.backend.connectors.ParameterDefinition;
import io.github.natank25.backend.connectors.PublishedKeys;
import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A Reaction that sends the text of its {@code text} parameter to one use case of the AI service. Each node declares
 * the keys that it publishes in its {@code outputs} parameter (see {@link PublishedKeys}); without it, the node
 * publishes all the outputs of its type. The subclasses give the use case and the catalog definition.
 */
abstract class AiReaction implements ReactionRunner, DryRunnable {

    private final AiGateway gateway;
    private final String useCase;

    AiReaction(AiGateway gateway, String useCase) {
        this.gateway = gateway;
        this.useCase = useCase;
    }

    /** The parameter where a node declares its keys, shared by the two AI Reactions. */
    static ParameterDefinition outputsParameter(String defaultKey) {
        return ParameterDefinition.optional(
                PublishedKeys.PARAMETER,
                "Published keys",
                "string",
                "Keys that this block publishes, separated by commas. Without a value: " + defaultKey + ".");
    }

    /** The AI service changes nothing outside AREA, so a second run has no other effect. */
    @Override
    public boolean idempotent() {
        return true;
    }

    @Override
    public Map<String, Object> run(StepContext context) throws StepException {
        String text = text(context.config());
        List<String> keys = PublishedKeys.declared(definition(), context.config());
        Map<String, String> outputs = gateway.generate(context.ownerId(), useCase, text, keys);
        Map<String, Object> published = new LinkedHashMap<>();
        keys.forEach(key -> published.put(key, outputs.get(key)));
        return published;
    }

    /** Shows the request that the AI service would send to its provider, with the prompt of the use case. */
    @Override
    public Map<String, Object> dryRun(Map<String, Object> config) throws StepException {
        Map<String, Object> safeConfig = config == null ? Map.of() : config;
        return gateway.dryRun(useCase, text(safeConfig), PublishedKeys.declared(definition(), safeConfig));
    }

    private String text(Map<String, Object> config) throws StepException {
        Object value = config.get("text");
        String text = value == null ? "" : value.toString().strip();
        if (text.isEmpty()) {
            throw StepException.permanent(typeKey() + " needs a 'text'");
        }
        return text;
    }
}
