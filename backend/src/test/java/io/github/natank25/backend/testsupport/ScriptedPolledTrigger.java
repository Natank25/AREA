package io.github.natank25.backend.testsupport;

import io.github.natank25.backend.common.LocalizedMessage;
import io.github.natank25.backend.connectors.CapabilityDefinition;
import io.github.natank25.backend.connectors.ParameterDefinition;
import io.github.natank25.backend.connectors.PollRequest;
import io.github.natank25.backend.connectors.PollResult;
import io.github.natank25.backend.connectors.PolledTrigger;
import io.github.natank25.backend.connectors.StepException;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * The polled trigger {@code test.polled}: each poll runs the next step queued with {@link #then}. Its config takes an
 * optional {@code interval}, an ISO-8601 duration. Import it with {@link TestConnectorService}.
 */
public class ScriptedPolledTrigger implements PolledTrigger {

    public static final String TYPE_KEY = "test.polled";

    /** One poll of the script. */
    @FunctionalInterface
    public interface Step {
        PollResult poll(PollRequest request) throws StepException;
    }

    private final Deque<Step> steps = new ArrayDeque<>();

    private final List<PollRequest> requests = new ArrayList<>();

    /** Queues the next poll. */
    public synchronized ScriptedPolledTrigger then(Step step) {
        steps.add(step);
        return this;
    }

    /** The requests received so far, oldest first. */
    public synchronized List<PollRequest> requests() {
        return List.copyOf(requests);
    }

    public synchronized void reset() {
        steps.clear();
        requests.clear();
    }

    @Override
    public String typeKey() {
        return TYPE_KEY;
    }

    @Override
    public CapabilityDefinition definition() {
        return new CapabilityDefinition(
                TYPE_KEY,
                "Polled",
                "Test trigger that polls.",
                List.of(ParameterDefinition.optional("interval", "Interval", "string", "ISO-8601 duration.")),
                List.of(),
                true);
    }

    @Override
    public List<LocalizedMessage> validate(Map<String, Object> config) {
        Object interval = config.get("interval");
        if (interval == null) {
            return List.of();
        }
        try {
            Duration.parse(interval.toString());
            return List.of();
        } catch (DateTimeParseException e) {
            // Not in the message files, so the message is the code itself.
            return List.of(LocalizedMessage.of("test.interval"));
        }
    }

    @Override
    public Duration interval(Map<String, Object> config) {
        Object interval = config.get("interval");
        return interval == null ? PolledTrigger.super.interval(config) : Duration.parse(interval.toString());
    }

    @Override
    public PollResult poll(PollRequest request) throws StepException {
        Step step;
        synchronized (this) {
            requests.add(request);
            step = steps.poll();
        }
        if (step == null) {
            throw new IllegalStateException("No poll queued");
        }
        return step.poll(request);
    }
}
