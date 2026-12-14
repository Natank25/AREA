package io.github.natank25.backend.execution;

import io.github.natank25.backend.common.LowercaseEnumConverter;
import jakarta.persistence.Converter;

public enum StepStatus {
    RUNNING,
    SUCCEEDED,
    FAILED,
    SKIPPED;

    /** Stores the value in lowercase, as the schema's CHECK constraint expects. */
    @Converter(autoApply = true)
    public static class DbConverter extends LowercaseEnumConverter<StepStatus> {
        public DbConverter() {
            super(StepStatus.class);
        }
    }
}
