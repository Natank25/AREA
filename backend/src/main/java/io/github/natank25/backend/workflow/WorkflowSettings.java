package io.github.natank25.backend.workflow;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Execution settings of a workflow version. When a version is saved, a {@code null} field takes the
 * database default; a version read back always has every field set.
 *
 * @param stepTimeout longest time a single step may run (default 30 s)
 * @param lease how long a worker holds a job before another worker may take it over (default 2 min)
 * @param retryBackoff delay before the first retry, doubled for each later retry (default 30 s)
 * @param maxAttempts number of times a job is run before the execution fails (default 3)
 * @param scheduleInterval time between two runs of a scheduled trigger (default 1 h)
 */
public record WorkflowSettings(
        Duration stepTimeout, Duration lease, Duration retryBackoff, Integer maxAttempts, Duration scheduleInterval) {

    /** Every field left to the database default. */
    public static final WorkflowSettings DEFAULTS = new WorkflowSettings(null, null, null, null, null);

    /** Lists the problems of these settings, one message per field. Empty when they are valid. */
    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        requirePositive(errors, "stepTimeout", stepTimeout);
        requirePositive(errors, "lease", lease);
        requirePositive(errors, "retryBackoff", retryBackoff);
        requirePositive(errors, "scheduleInterval", scheduleInterval);
        if (maxAttempts != null && maxAttempts < 1) {
            errors.add("maxAttempts must be at least 1");
        }
        return errors;
    }

    private static void requirePositive(List<String> errors, String name, Duration value) {
        if (value != null && (value.isZero() || value.isNegative())) {
            errors.add(name + " must be positive");
        }
    }
}
