package io.github.natank25.backend.auth;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OidcIdentityRepository extends JpaRepository<OidcIdentity, UUID> {

    Optional<OidcIdentity> findByProviderAndSubject(String provider, String subject);
}
