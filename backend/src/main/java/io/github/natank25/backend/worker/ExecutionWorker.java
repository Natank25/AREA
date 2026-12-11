package io.github.natank25.backend.worker;

import io.github.natank25.backend.common.AreaProperties;
import io.github.natank25.backend.execution.ClaimedJob;
import io.github.natank25.backend.execution.ExecutionRunner;
import io.github.natank25.backend.execution.JobQueue;
import jakarta.annotation.PreDestroy;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Execution side of the worker: takes queued jobs and runs them, up to {@code
 * area.worker.concurrency} at a time, each on its own virtual thread. A job that fails is logged and
 * never stops the loop or the other jobs.
 *
 * <p>When the worker stops, it claims no new job and gives the running ones {@code
 * area.worker.shutdown-grace} to finish. It then stops the {@link ExecutionRunner}: a job still
 * running is left without recording a failure, keeps its lease and is taken again once the lease
 * expires.
 */
@Component
@Profile("worker")
public class ExecutionWorker {

    private static final Logger LOG = LoggerFactory.getLogger(ExecutionWorker.class);

    private final JobQueue queue;
    private final ExecutionRunner runner;
    private final Semaphore slots;
    private final Duration shutdownGrace;
    private volatile boolean stopping;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final String workerId =
            hostName() + "-" + UUID.randomUUID().toString().substring(0, 8);

    public ExecutionWorker(JobQueue queue, ExecutionRunner runner, AreaProperties properties) {
        this.queue = queue;
        this.runner = runner;
        this.slots = new Semaphore(properties.getWorker().getConcurrency());
        this.shutdownGrace = properties.getWorker().getShutdownGrace();
    }

    /** Claims jobs while a slot is free and starts each one; returns when the queue is empty. */
    @Scheduled(fixedDelayString = "#{@areaProperties.worker.pollInterval.toMillis()}")
    public void runQueuedJobs() {
        while (!stopping && slots.tryAcquire()) {
            Optional<ClaimedJob> job;
            try {
                job = queue.claim(workerId);
            } catch (RuntimeException e) {
                slots.release();
                LOG.warn("Could not claim a job", e);
                return;
            }
            if (job.isEmpty()) {
                slots.release();
                return;
            }
            executor.execute(() -> run(job.get()));
        }
    }

    public String getWorkerId() {
        return workerId;
    }

    /** Stops claiming jobs, waits for the running ones up to the grace period, then interrupts the rest. */
    @PreDestroy
    void shutdown() throws InterruptedException {
        stopping = true;
        executor.shutdown();
        if (executor.awaitTermination(shutdownGrace.toMillis(), TimeUnit.MILLISECONDS)) {
            return;
        }
        LOG.info("Jobs still running after {}; leaving them to be taken again", shutdownGrace);
        runner.stop();
        executor.shutdownNow();
        executor.awaitTermination(1, TimeUnit.SECONDS);
    }

    private void run(ClaimedJob job) {
        try {
            runner.run(job);
        } catch (RuntimeException e) {
            LOG.error("Job {} of execution {} failed", job.jobId(), job.executionId(), e);
        } finally {
            slots.release();
        }
    }

    private static String hostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "worker";
        }
    }
}
