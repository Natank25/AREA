package io.github.natank25.backend.execution;

import static io.github.natank25.backend.testsupport.EngineIntegrationTest.NodeSpec.trigger;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.natank25.backend.hooks.OccurrenceIntake;
import io.github.natank25.backend.hooks.SubscriptionMode;
import io.github.natank25.backend.testsupport.EngineIntegrationTest;
import io.github.natank25.backend.workflow.WorkflowSettings;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Limit;

class JobQueueTests extends EngineIntegrationTest {

    @Autowired
    private JobQueue queue;

    @Autowired
    private JobRepository jobs;

    @Autowired
    private OccurrenceIntake intake;

    private TestWorkflow workflow(WorkflowSettings settings) {
        return workflow(user(), SubscriptionMode.MANUAL, settings, trigger("area.manual", null));
    }

    private List<UUID> queue(TestWorkflow workflow, int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> intake.accept(workflow.subscriptionId(), "event-" + i, Map.of())
                        .orElseThrow())
                .toList();
    }

    @Test
    void claimLocksTheJobForTheLeaseOfTheWorkflow() {
        TestWorkflow workflow = workflow(new WorkflowSettings(null, Duration.ofMinutes(7), null, null, null));
        UUID executionId = queue(workflow, 1).getFirst();

        ClaimedJob claimed = queue.claim("worker-a").orElseThrow();

        assertThat(claimed.executionId()).isEqualTo(executionId);
        assertThat(claimed.attempt()).isEqualTo(1);
        assertThat(claimed.settings().lease()).isEqualTo(Duration.ofMinutes(7));
        assertThat(claimed.settings().maxAttempts()).isEqualTo(3);
        Job job = jobs.findById(claimed.jobId()).orElseThrow();
        assertThat(job.getStatus()).isEqualTo(JobStatus.RUNNING);
        assertThat(job.getLockedBy()).isEqualTo("worker-a");
        assertThat(job.getLockedUntil()).isAfter(Instant.now().plus(Duration.ofMinutes(6)));
        assertThat(queue.claim("worker-b")).isEmpty();
    }

    @Test
    void lockedRowIsSkippedInsteadOfWaitedFor() throws Exception {
        queue(workflow(WorkflowSettings.DEFAULTS), 2);
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CompletableFuture<UUID> holder = CompletableFuture.supplyAsync(() -> transactions.execute(status -> {
            UUID id = jobs.findClaimable(JobStatus.PENDING, JobStatus.RUNNING, Instant.now(), Limit.of(1))
                    .getFirst()
                    .getId();
            locked.countDown();
            await(release);
            return id;
        }));
        assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();

        Optional<ClaimedJob> claimed =
                CompletableFuture.supplyAsync(() -> queue.claim("worker-b")).get(5, TimeUnit.SECONDS);
        release.countDown();

        assertThat(claimed).isPresent();
        assertThat(claimed.get().jobId()).isNotEqualTo(holder.get(10, TimeUnit.SECONDS));
    }

    @Test
    void concurrentWorkersNeverClaimTheSameJob() throws Exception {
        queue(workflow(WorkflowSettings.DEFAULTS), 20);
        Set<UUID> claimed = java.util.concurrent.ConcurrentHashMap.newKeySet();
        List<CompletableFuture<Integer>> workers = IntStream.range(0, 4)
                .mapToObj(i -> CompletableFuture.supplyAsync(() -> {
                    int count = 0;
                    Optional<ClaimedJob> job;
                    while ((job = queue.claim("worker-" + i)).isPresent()) {
                        assertThat(claimed.add(job.get().jobId())).isTrue();
                        count++;
                    }
                    return count;
                }))
                .toList();

        int total = 0;
        for (CompletableFuture<Integer> worker : workers) {
            total += worker.get(30, TimeUnit.SECONDS);
        }

        assertThat(total).isEqualTo(20);
        assertThat(new HashSet<>(claimed)).hasSize(20);
    }

    @Test
    void jobOfAStoppedWorkerIsClaimedAgainAfterItsLease() {
        queue(workflow(WorkflowSettings.DEFAULTS), 1);
        ClaimedJob first = queue.claim("worker-a").orElseThrow();
        expireLease(first);

        ClaimedJob second = queue.claim("worker-b").orElseThrow();

        assertThat(second.jobId()).isEqualTo(first.jobId());
        assertThat(second.attempt()).isEqualTo(2);
    }

    @Test
    void workerThatLostItsLeaseChangesNothing() {
        queue(workflow(WorkflowSettings.DEFAULTS), 1);
        ClaimedJob stale = queue.claim("worker-a").orElseThrow();
        expireLease(stale);
        ClaimedJob current = queue.claim("worker-b").orElseThrow();

        assertThat(queue.complete(stale)).isFalse();
        assertThat(queue.heartbeat(stale)).isFalse();
        assertThat(jobs.findById(current.jobId()).orElseThrow().getStatus()).isEqualTo(JobStatus.RUNNING);
        assertThat(queue.complete(current)).isTrue();
        assertThat(jobs.findById(current.jobId()).orElseThrow().getStatus()).isEqualTo(JobStatus.DONE);
    }

    @Test
    void retryPutsTheJobBackAfterTheBackoff() {
        queue(workflow(new WorkflowSettings(null, null, Duration.ofMinutes(1), null, null)), 1);
        ClaimedJob claimed = queue.claim("worker-a").orElseThrow();

        assertThat(queue.retryLater(claimed)).isTrue();

        Job job = jobs.findById(claimed.jobId()).orElseThrow();
        assertThat(job.getStatus()).isEqualTo(JobStatus.PENDING);
        assertThat(job.getLockedBy()).isNull();
        assertThat(job.getAvailableAt()).isAfter(Instant.now().plusSeconds(50));
        assertThat(queue.claim("worker-a")).isEmpty();
    }

    @Test
    void backoffDoublesForEachAttempt() {
        assertThat(JobQueue.backoff(Duration.ofSeconds(30), 1)).isEqualTo(Duration.ofSeconds(30));
        assertThat(JobQueue.backoff(Duration.ofSeconds(30), 3)).isEqualTo(Duration.ofMinutes(2));
    }

    private void expireLease(ClaimedJob claimed) {
        Job job = jobs.findById(claimed.jobId()).orElseThrow();
        job.setLockedUntil(Instant.now().minusSeconds(1));
        jobs.save(job);
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
