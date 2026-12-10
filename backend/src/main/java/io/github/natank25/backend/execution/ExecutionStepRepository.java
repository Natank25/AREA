package io.github.natank25.backend.execution;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExecutionStepRepository extends JpaRepository<ExecutionStep, UUID> {}
