package io.github.natank25.backend.execution;

import io.github.natank25.backend.common.LowercaseEnumConverter;
import jakarta.persistence.Converter;

public enum JobStatus {
    PENDING,
    RUNNING,
    DONE,
    FAILED;

    /** Stores the value in lowercase, as the schema's CHECK constraint expects. */
    @Converter(autoApply = true)
    public static class DbConverter extends LowercaseEnumConverter<JobStatus> {
        public DbConverter() {
            super(JobStatus.class);
        }
    }
}
