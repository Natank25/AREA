package io.github.natank25.backend.workflow;

import io.github.natank25.backend.common.LowercaseEnumConverter;
import jakarta.persistence.Converter;

public enum NodeKind {
    TRIGGER,
    CONDITION,
    REACTION;

    /** Stores the value in lowercase, as the schema's CHECK constraint expects. */
    @Converter(autoApply = true)
    public static class DbConverter extends LowercaseEnumConverter<NodeKind> {
        public DbConverter() {
            super(NodeKind.class);
        }
    }
}
