package io.github.natank25.backend.connectors.area;

import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.ConditionRunner;
import io.github.natank25.backend.connectors.ParameterDefinition;
import io.github.natank25.backend.connectors.StepContext;
import io.github.natank25.backend.connectors.StepException;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * True when the text {@code value} contains {@code contains}. Case is ignored unless {@code
 * ignoreCase} is {@code false}. Example: {@code {"value": "{{ trigger.subject }}", "contains":
 * "urgent"}}.
 */
@Component
public class ContainsCondition implements ConditionRunner {

    public static final String TYPE_KEY = "area.contains";

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Text contains",
                "Selects the true branch when a text contains another text, and the false branch otherwise.",
                List.of(
                        ParameterDefinition.required(
                                "value", "Text", "string", "Text to search, such as an action output."),
                        ParameterDefinition.required("contains", "Searched text", "string", "Text to look for."),
                        ParameterDefinition.optional(
                                "ignoreCase", "Ignore case", "boolean", "Whether case is ignored; defaults to true.")),
                List.of(),
                List.of("text", "comparison"));
    }

    @Override
    public boolean evaluate(StepContext context) throws StepException {
        Object value = context.config().get("value");
        Object contains = context.config().get("contains");
        if (value == null || contains == null) {
            throw StepException.permanent("area.contains needs 'value' and 'contains'");
        }
        String text = value.toString();
        String part = contains.toString();
        if (!Boolean.FALSE.equals(context.config().get("ignoreCase"))) {
            text = text.toLowerCase(Locale.ROOT);
            part = part.toLowerCase(Locale.ROOT);
        }
        return text.contains(part);
    }
}
