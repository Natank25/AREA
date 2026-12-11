package io.github.natank25.backend.hooks;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OccurrenceRepository extends JpaRepository<Occurrence, UUID> {

    /**
     * Records an occurrence unless the same event was already recorded for the subscription (D9).
     * Native because JPA has no {@code ON CONFLICT}: a duplicate {@code save()} would abort the
     * transaction.
     *
     * @param payload the payload as JSON text
     * @return the new occurrence id, or empty when the event is a duplicate
     */
    @Query(value = """
        INSERT INTO hooks.occurrences (subscription_id, external_event_id, payload)
        VALUES (:subscriptionId, :externalEventId, CAST(:payload AS jsonb))
        ON CONFLICT (subscription_id, external_event_id) DO NOTHING
        RETURNING id
        """, nativeQuery = true)
    Optional<UUID> insertIfAbsent(
            @Param("subscriptionId") UUID subscriptionId,
            @Param("externalEventId") String externalEventId,
            @Param("payload") String payload);
}
