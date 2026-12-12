package io.github.natank25.backend.connections;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OAuthAuthorizationStateRepository extends JpaRepository<OAuthAuthorizationState, String> {

    void deleteAllByExpiresAtBefore(Instant expiresAt);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select state from OAuthAuthorizationState state where state.stateHash = :stateHash")
    Optional<OAuthAuthorizationState> findByStateHashForUpdate(@Param("stateHash") String stateHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select state from OAuthAuthorizationState state where state.completionCodeHash = :completionCodeHash")
    Optional<OAuthAuthorizationState> findByCompletionCodeHashForUpdate(
            @Param("completionCodeHash") String completionCodeHash);
}
