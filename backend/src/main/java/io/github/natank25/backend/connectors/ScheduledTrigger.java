package io.github.natank25.backend.connectors;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A trigger that fires at times computed from its node config, such as every hour or every day at
 * 8:00. The worker fires it when its subscription's {@code next_run_at} is reached, then asks it for
 * the following time.
 */
public interface ScheduledTrigger {

    /** The {@code type_key} of the trigger nodes this implementation handles. */
    String typeKey();

    /**
     * Lists the problems of a trigger node's config, one message per field, so a version with an
     * invalid config can be refused when it is saved. Empty when the config is valid.
     */
    List<String> validate(Map<String, Object> config);

    /**
     * The first run strictly after {@code now}, following the run planned at {@code previous}. Runs
     * missed while no worker was up are skipped.
     *
     * @return empty when the config is invalid (see {@link #validate}) or the trigger will not fire
     *     again
     */
    Optional<Instant> nextRun(Map<String, Object> config, Instant previous, Instant now);
}
