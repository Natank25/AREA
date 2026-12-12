package io.github.natank25.backend.auth;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OidcLoginCodeRepository extends JpaRepository<OidcLoginCode, String> {

    void deleteAllByExpiresAtBefore(Instant expiresAt);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select code from OidcLoginCode code where code.codeHash = :codeHash")
    Optional<OidcLoginCode> findByCodeHashForUpdate(@Param("codeHash") String codeHash);
}
