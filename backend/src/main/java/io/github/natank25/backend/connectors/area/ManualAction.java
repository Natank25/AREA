package io.github.natank25.backend.connectors.area;

import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.TriggerCapability;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Starts a workflow when its owner runs it, with {@code POST /workflows/{workflowId}/run}. Firing is done by
 * {@code hooks.ManualTrigger}; this bean declares the action in the catalog. Its output is the JSON object
 * posted with the request, so its fields are chosen by the caller.
 */
@Component
public class ManualAction implements TriggerCapability {

    public static final String TYPE_KEY = "area.manual";

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Manual start",
                "Starts the workflow when a user runs it from AREA. The input sent with the run is the output.",
                List.of(),
                List.of(),
                true,
                List.of("manual", "workflow"));
    }
}
