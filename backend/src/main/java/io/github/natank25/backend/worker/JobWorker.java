package io.github.natank25.backend.worker;

import io.github.natank25.backend.common.AreaProperties;
import io.github.natank25.backend.execution.ClaimedJob;
import io.github.natank25.backend.execution.ExecutionRunner;
import io.github.natank25.backend.execution.JobQueue;
import io.github.natank25.backend.hooks.ScheduleTick;
import jakarta.annotation.PreDestroy;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Takes queued jobs and runs them, up to {@code area.worker.concurrency} at a time, each on its own
 * virtual thread. A job that fails is logged and never stops the loop or the other jobs. A job left
 * unfinished when the worker stops keeps its lease and is taken again once the lease expires.
 *
 * <p>The worker also fires the scheduled triggers that are due.
 */
@Component
@EnableScheduling
@Profile("worker")
public class JobWorker {

    private static final Logger LOG = LoggerFactory.getLogger(JobWorker.class);

    private final JobQueue queue;
    private final ExecutionRunner runner;
    private final ScheduleTick scheduleTick;
    private final Semaphore slots;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final String workerId =
            hostName() + "-" + UUID.randomUUID().toString().substring(0, 8);

    public JobWorker(JobQueue queue, ExecutionRunner runner, ScheduleTick scheduleTick, AreaProperties properties) {
        this.queue = queue;
        this.runner = runner;
        this.scheduleTick = scheduleTick;
        this.slots = new Semaphore(properties.getWorker().getConcurrency());
    }

    @Scheduled(fixedDelayString = "#{@areaProperties.worker.pollInterval.toMillis()}")
    public void poll() {
        while (slots.tryAcquire()) {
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

    /** Fires up to 100 due schedules per tick, so the job loop is never starved. */
    @Scheduled(fixedDelayString = "#{@areaProperties.worker.pollInterval.toMillis()}")
    public void fireSchedules() {
        try {
            for (int i = 0; i < 100 && scheduleTick.fireNext(); i++) {
                // each call fires one schedule in its own transaction
            }
        } catch (RuntimeException e) {
            LOG.warn("Could not fire scheduled triggers", e);
        }
    }

    public String getWorkerId() {
        return workerId;
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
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
