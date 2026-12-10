package io.github.natank25.backend.execution;

import io.github.natank25.backend.connectors.ConditionRunner;
import io.github.natank25.backend.connectors.ReactionRunner;
import io.github.natank25.backend.connectors.StepException;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** Finds the runner of a node by its {@code type_key}. */
@Component
public class RunnerRegistry {

    private final Map<String, ReactionRunner> reactions;

    private final Map<String, ConditionRunner> conditions;

    public RunnerRegistry(ObjectProvider<ReactionRunner> reactions, ObjectProvider<ConditionRunner> conditions) {
        this.reactions = reactions
                .orderedStream()
                .collect(Collectors.toUnmodifiableMap(ReactionRunner::typeKey, Function.identity()));
        this.conditions = conditions
                .orderedStream()
                .collect(Collectors.toUnmodifiableMap(ConditionRunner::typeKey, Function.identity()));
    }

    public ReactionRunner reaction(String typeKey) throws StepException {
        ReactionRunner runner = reactions.get(typeKey);
        if (runner == null) {
            throw StepException.permanent("Unknown reaction type " + typeKey);
        }
        return runner;
    }

    public ConditionRunner condition(String typeKey) throws StepException {
        ConditionRunner runner = conditions.get(typeKey);
        if (runner == null) {
            throw StepException.permanent("Unknown condition type " + typeKey);
        }
        return runner;
    }
}
