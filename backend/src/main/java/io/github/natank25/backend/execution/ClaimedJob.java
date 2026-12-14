package io.github.natank25.backend.execution;

import io.github.natank25.backend.workflow.WorkflowSettings;
import java.util.UUID;

/**
 * A job held by a worker.
 *
 * @param attempt the number of this run of the job, from 1
 * @param settings the effective settings of the execution's workflow version
 */
public record ClaimedJob(UUID jobId, UUID executionId, int attempt, String workerId, WorkflowSettings settings) {}
