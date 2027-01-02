/*
 ** EPITECH PROJECT, 2026
 ** Area
 ** File description:
 ** DryRunnable
 */

package io.github.natank25.backend.connectors;

import java.util.Map;

/**
 * A Reaction that can show what it would send to its service, without sending it. The catalog marks its type with
 * {@code dryRun}, and {@code POST /api/v1/reactions/{typeKey}/dry-run} calls it.
 *
 * <p>A dry run changes nothing and costs nothing: no call to a model, no quota, no cache.
 */
public interface DryRunnable {

    /**
     * What the Reaction would send for this config. The config holds the values as the client has them: a
     * reference such as {@code {{ start.message }}} stays as it is.
     *
     * @throws StepException permanent when the config is not valid; retryable when the service cannot be reached
     */
    Map<String, Object> dryRun(Map<String, Object> config) throws StepException;
}
