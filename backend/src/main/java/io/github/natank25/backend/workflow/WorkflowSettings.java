package io.github.natank25.backend.workflow;

import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Execution settings of a workflow version. Every field is optional: a {@code null} field uses the
 * server default. Durations are stored as ISO-8601 strings, such as {@code PT30S}.
 *
 * @param stepTimeout longest time a single step may run
 * @param lease how long a worker holds a job before another worker may take it over
 * @param retryBackoff delay before the first retry, doubled for each later retry
 * @param maxAttempts number of times a job is run before the execution fails
 * @param scheduleInterval time between two runs of a scheduled trigger
 */
public record WorkflowSettings(
        Duration stepTimeout, Duration lease, Duration retryBackoff, Integer maxAttempts, Duration scheduleInterval) {

    public static final WorkflowSettings EMPTY = new WorkflowSettings(null, null, null, null, null);

    static final String STEP_TIMEOUT = "stepTimeout";
    static final String LEASE = "lease";
    static final String RETRY_BACKOFF = "retryBackoff";
    static final String MAX_ATTEMPTS = "maxAttempts";
    static final String SCHEDULE_INTERVAL = "scheduleInterval";

    /** Reads the settings from their JSON form. Throws {@link IllegalArgumentException} on a malformed value. */
    public static WorkflowSettings fromJson(Map<String, Object> json) {
        if (json == null) {
            return EMPTY;
        }
        return new WorkflowSettings(
                duration(json, STEP_TIMEOUT),
                duration(json, LEASE),
                duration(json, RETRY_BACKOFF),
                integer(json, MAX_ATTEMPTS),
                duration(json, SCHEDULE_INTERVAL));
    }

    public Map<String, Object> toJson() {
        Map<String, Object> json = new LinkedHashMap<>();
        putIfPresent(json, STEP_TIMEOUT, stepTimeout);
        putIfPresent(json, LEASE, lease);
        putIfPresent(json, RETRY_BACKOFF, retryBackoff);
        if (maxAttempts != null) {
            json.put(MAX_ATTEMPTS, maxAttempts);
        }
        putIfPresent(json, SCHEDULE_INTERVAL, scheduleInterval);
        return json;
    }

    /** Lists the problems of these settings, one message per field. Empty when they are valid. */
    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        requirePositive(errors, STEP_TIMEOUT, stepTimeout);
        requirePositive(errors, LEASE, lease);
        requirePositive(errors, RETRY_BACKOFF, retryBackoff);
        requirePositive(errors, SCHEDULE_INTERVAL, scheduleInterval);
        if (maxAttempts != null && maxAttempts < 1) {
            errors.add(MAX_ATTEMPTS + " must be at least 1");
        }
        return errors;
    }

    /** Fills the missing fields with {@code defaults}. */
    public WorkflowSettings withDefaults(WorkflowSettings defaults) {
        return new WorkflowSettings(
                stepTimeout != null ? stepTimeout : defaults.stepTimeout,
                lease != null ? lease : defaults.lease,
                retryBackoff != null ? retryBackoff : defaults.retryBackoff,
                maxAttempts != null ? maxAttempts : defaults.maxAttempts,
                scheduleInterval != null ? scheduleInterval : defaults.scheduleInterval);
    }

    private static Duration duration(Map<String, Object> json, String key) {
        Object value = json.get(key);
        if (value == null) {
            return null;
        }
        try {
            return Duration.parse(value.toString());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(key + " is not an ISO-8601 duration: " + value, e);
        }
    }

    private static Integer integer(Map<String, Object> json, String key) {
        Object value = json.get(key);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.valueOf(value.toString());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " is not an integer: " + value, e);
        }
    }

    private static void putIfPresent(Map<String, Object> json, String key, Duration value) {
        if (value != null) {
            json.put(key, value.toString());
        }
    }

    private static void requirePositive(List<String> errors, String key, Duration value) {
        if (value != null && (value.isZero() || value.isNegative())) {
            errors.add(key + " must be positive");
        }
    }
}
