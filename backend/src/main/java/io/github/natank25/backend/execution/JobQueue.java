package io.github.natank25.backend.execution;

import io.github.natank25.backend.workflow.WorkflowSettings;
import io.github.natank25.backend.workflow.WorkflowVersion;
import io.github.natank25.backend.workflow.WorkflowVersionRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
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

    public JobQueue(JobRepository jobs, ExecutionRepository executions, WorkflowVersionRepository versions) {
        this.jobs = jobs;
        this.executions = executions;
        this.versions = versions;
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
        return update(claimed, job -> extendLease(job, claimed));
    }

    /**
     * Runs {@code write} in one transaction with the check that the worker still holds the job, the
     * job's row staying locked until the commit, and extends the lease. Every write of a run goes
     * through here, so a worker that lost the job writes nothing, each write also serves as a
     * heartbeat, and the other job changes made by {@code write} (such as {@link #complete}) commit
     * together with it.
     *
     * @param write returns a non-null result
     * @return the result of {@code write}, or empty, with nothing written, when the worker no longer
     *     holds the job
     */
    @Transactional
    public <T> Optional<T> whileHolding(ClaimedJob claimed, Supplier<T> write) {
        return held(claimed).map(job -> {
            extendLease(job, claimed);
            return write.get();
        });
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
        Optional<Job> job = held(claimed);
        job.ifPresent(change);
        return job.isPresent();
    }

    /** The job, locked, if the worker still holds it. */
    private Optional<Job> held(ClaimedJob claimed) {
        return jobs.findByIdAndLockedByAndAttempts(claimed.jobId(), claimed.workerId(), claimed.attempt());
    }

    private static void extendLease(Job job, ClaimedJob claimed) {
        job.setLockedUntil(Instant.now().plus(claimed.settings().lease()));
    }

    private static void release(Job job, JobStatus status) {
        job.setStatus(status);
        job.setLockedBy(null);
        job.setLockedUntil(null);
    }

    private WorkflowSettings settingsOf(Job job) {
        return executions
                .findById(job.getExecutionId())
                .flatMap(execution -> versions.findById(execution.getWorkflowVersionId()))
                .map(WorkflowVersion::getSettings)
                .orElseThrow();
    }
}
