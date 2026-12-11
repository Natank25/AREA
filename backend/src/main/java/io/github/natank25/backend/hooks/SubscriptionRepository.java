package io.github.natank25.backend.hooks;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.QueryHints;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    Optional<Subscription> findByWorkflowId(UUID workflowId);

    /** Locks a subscription, waiting for a worker that holds it. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Subscription> findLockedById(UUID id);

    /** Locks subscriptions of a mode that are due, skipping the ones another worker holds. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "-2"))
    List<Subscription> findByModeAndNextRunAtLessThanEqualOrderByNextRunAt(
            SubscriptionMode mode, Instant now, Limit limit);
}
