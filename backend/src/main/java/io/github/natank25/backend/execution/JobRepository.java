package io.github.natank25.backend.execution;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

public interface JobRepository extends JpaRepository<Job, UUID> {

    /** Lock timeout hint value that makes Hibernate add {@code SKIP LOCKED} to {@code FOR UPDATE}. */
    String SKIP_LOCKED = "-2";

    /**
     * Locks jobs that a worker may take: pending jobs that are due, and running jobs whose lease
     * expired because their worker stopped. Rows locked by another worker are skipped, so two
     * workers never get the same job.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = SKIP_LOCKED))
    @Query("""
        select j from Job j
        where (j.status = :pending and j.availableAt <= :now)
           or (j.status = :running and j.lockedUntil < :now)
        order by j.availableAt
        """)
    List<Job> findClaimable(
            @Param("pending") JobStatus pending,
            @Param("running") JobStatus running,
            @Param("now") Instant now,
            Limit limit);

    /** Locks a job only if the given worker still holds it for the given attempt. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Job> findByIdAndLockedByAndAttempts(UUID id, String lockedBy, int attempts);

    Optional<Job> findByExecutionId(UUID executionId);
}
