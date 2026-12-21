package io.github.natank25.backend.connections;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface ServiceConnectionRepository extends JpaRepository<ServiceConnection, UUID> {

    List<ServiceConnection> findAllByUserIdOrderByServiceKeyAsc(UUID userId);

    Optional<ServiceConnection> findByUserIdAndServiceKey(UUID userId, String serviceKey);

    /** Locks the connection until the end of the transaction, so only one process refreshes its token at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select connection from ServiceConnection connection
        where connection.userId = :userId and connection.serviceKey = :serviceKey
        """)
    Optional<ServiceConnection> findByUserIdAndServiceKeyForUpdate(
            @Param("userId") UUID userId, @Param("serviceKey") String serviceKey);

    @Modifying
    @Transactional
    @Query("""
        delete from ServiceConnection connection
        where connection.userId = :userId and connection.serviceKey = :serviceKey
        """)
    int deleteByUserIdAndServiceKey(@Param("userId") UUID userId, @Param("serviceKey") String serviceKey);
}
