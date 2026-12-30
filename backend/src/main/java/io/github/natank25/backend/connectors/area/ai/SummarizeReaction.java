/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** SummarizeReaction
 */

package io.github.natank25.backend.connectors.area.ai;

import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.OutputDefinition;
import io.github.natank25.backend.connectors.ParameterDefinition;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Summarizes a text in a few words. Example: {@code {"text": "{{ action.message }}"}}, then a notification with
 * {@code {{ summarize.summary }}} in its body. Output: {@code summary}.
 */
@Component
public class SummarizeReaction extends AiReaction {

    public static final String TYPE_KEY = "area.ai.summarize";

    public SummarizeReaction(AiGateway gateway) {
        super(gateway, "summarize");
    }

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Summarize a text",
                "Gives a short summary of a text.",
                List.of(
                        ParameterDefinition.required(
                                "text", "Text", "string", "Text to summarize, such as an Action output."),
                        outputsParameter("summary")),
                List.of(new OutputDefinition("summary", "Summary", "string", "The short summary.")),
                List.of("ai", "text"));
    }
}
