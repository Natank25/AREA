package io.github.natank25.backend.execution;

import io.github.natank25.backend.common.AreaProperties;
import io.github.natank25.backend.workflow.WorkflowSettings;
import io.github.natank25.backend.workflow.WorkflowVersionRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Consumer;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The work queue stored in {@code execution.jobs} (D14).
 *
 * <p>A worker claims a job with {@code SELECT ... FOR UPDATE SKIP LOCKED} and holds it for the
 * lease of the workflow's settings, extending it after each step. A job whose lease expires, because
 * its worker stopped, can be claimed again. Every later change checks that the worker still holds the
 * job, so a worker that lost its lease changes nothing.
 */
@Service
public class JobQueue {

    private final JobRepository jobs;
    private final ExecutionRepository executions;
    private final WorkflowVersionRepository versions;
    private final AreaProperties properties;

    public JobQueue(
            JobRepository jobs,
            ExecutionRepository executions,
            WorkflowVersionRepository versions,
            AreaProperties properties) {
        this.jobs = jobs;
        this.executions = executions;
        this.versions = versions;
        this.properties = properties;
    }

    /** Takes the next job that is due, if any. */
    @Transactional
    public Optional<ClaimedJob> claim(String workerId) {
        Instant now = Instant.now();
        return jobs.findClaimable(JobStatus.PENDING, JobStatus.RUNNING, now, Limit.of(1)).stream()
                .findFirst()
                .map(job -> {
                    WorkflowSettings settings = settingsOf(job);
                    job.setStatus(JobStatus.RUNNING);
                    job.setLockedBy(workerId);
                    job.setLockedUntil(now.plus(settings.lease()));
                    job.setAttempts(job.getAttempts() + 1);
                    return new ClaimedJob(job.getId(), job.getExecutionId(), job.getAttempts(), workerId, settings);
                });
    }

    /** Extends the lease. Returns false when the worker no longer holds the job. */
    @Transactional
    public boolean heartbeat(ClaimedJob claimed) {
        return update(
                claimed,
                job -> job.setLockedUntil(Instant.now().plus(claimed.settings().lease())));
    }

    /** Marks the job as done. */
    @Transactional
    public boolean complete(ClaimedJob claimed) {
        return update(claimed, job -> release(job, JobStatus.DONE));
    }

    /** Puts the job back in the queue after the backoff: {@code retryBackoff * 2^(attempt - 1)}. */
    @Transactional
    public boolean retryLater(ClaimedJob claimed) {
        Duration delay = backoff(claimed.settings().retryBackoff(), claimed.attempt());
        return update(claimed, job -> {
            release(job, JobStatus.PENDING);
            job.setAvailableAt(Instant.now().plus(delay));
        });
    }

    /** Marks the job as failed for good. */
    @Transactional
    public boolean fail(ClaimedJob claimed) {
        return update(claimed, job -> release(job, JobStatus.FAILED));
    }

    static Duration backoff(Duration base, int attempt) {
        return base.multipliedBy(1L << Math.min(Math.max(attempt - 1, 0), 20));
    }

    private boolean update(ClaimedJob claimed, Consumer<Job> change) {
        Optional<Job> job = jobs.findByIdAndLockedByAndAttempts(claimed.jobId(), claimed.workerId(), claimed.attempt());
        job.ifPresent(change);
        return job.isPresent();
    }

    private static void release(Job job, JobStatus status) {
        job.setStatus(status);
        job.setLockedBy(null);
        job.setLockedUntil(null);
    }

    private WorkflowSettings settingsOf(Job job) {
        WorkflowSettings defaults = properties.getWorkflow().toSettings();
        return executions
                .findById(job.getExecutionId())
                .flatMap(execution -> versions.findById(execution.getWorkflowVersionId()))
                .map(version -> version.getSettings().withDefaults(defaults))
                .orElse(defaults);
    }
}
