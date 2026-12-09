package io.github.natank25.backend.hooks;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OccurrenceRepository extends JpaRepository<Occurrence, UUID> {}
