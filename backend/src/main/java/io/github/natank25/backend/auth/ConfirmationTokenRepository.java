package io.github.natank25.backend.auth;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConfirmationTokenRepository extends JpaRepository<ConfirmationToken, UUID> {}
