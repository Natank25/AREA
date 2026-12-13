package io.github.natank25.backend.connections;

import io.github.natank25.backend.common.LowercaseEnumConverter;
import jakarta.persistence.Converter;

public enum ConnectionStatus {
    ACTIVE,
    EXPIRED,
    REVOKED,
    ERROR;

    /** Stores the value in lowercase, as the schema's CHECK constraint expects. */
    @Converter(autoApply = true)
    public static class DbConverter extends LowercaseEnumConverter<ConnectionStatus> {
        public DbConverter() {
            super(ConnectionStatus.class);
        }
    }
}
