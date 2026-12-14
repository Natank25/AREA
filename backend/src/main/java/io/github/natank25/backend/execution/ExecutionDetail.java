package io.github.natank25.backend.execution;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** A run with its steps, in the order they ran. A step retried has one entry per attempt. */
public record ExecutionDetail(ExecutionSummary execution, List<Step> steps) {

    public record Step(
            String nodeKey,
            int attempt,
            StepStatus status,
            Map<String, Object> input,
            Map<String, Object> output,
            Boolean conditionResult,
            String error,
            Instant startedAt,
            Instant finishedAt) {

        static Step of(ExecutionStep step) {
            return new Step(
                    step.getNodeKey(),
                    step.getAttempt(),
                    step.getStatus(),
                    step.getInput(),
                    step.getOutput(),
                    step.getConditionResult(),
                    step.getError(),
                    step.getStartedAt(),
                    step.getFinishedAt());
        }
    }
}
