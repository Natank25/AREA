/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** ClassifyReaction
 */

package io.github.natank25.backend.connectors.area.ai;

import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.ParameterDefinition;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Classifies a text as {@code urgent} or {@code normal}. Example: {@code {"text": "{{ action.message }}"}}, then a
 * Condition on {@code {{ classify.category }}}. Output: {@code category}.
 */
@Component
public class ClassifyReaction extends AiReaction {

    public static final String TYPE_KEY = "area.ai.classify";

    public ClassifyReaction(AiGateway gateway) {
        super(gateway, "classify");
    }

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Classify a text",
                "Gives the category of a text: urgent or normal.",
                List.of(
                        ParameterDefinition.required(
                                "text", "Text", "string", "Text to classify, such as an Action output."),
                        outputsParameter("category")),
                List.of(new OutputDefinition("category", "Category", "string", "urgent or normal.")),
                List.of("ai", "text"));
    }
}
