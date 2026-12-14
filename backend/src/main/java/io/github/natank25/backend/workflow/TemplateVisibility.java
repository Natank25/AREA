package io.github.natank25.backend.workflow;

import io.github.natank25.backend.common.LowercaseEnumConverter;
import jakarta.persistence.Converter;

public enum TemplateVisibility {
    PRIVATE,
    PUBLIC;

    /** Stores the value in lowercase, as the schema's CHECK constraint expects. */
    @Converter(autoApply = true)
    public static class DbConverter extends LowercaseEnumConverter<TemplateVisibility> {
        public DbConverter() {
            super(TemplateVisibility.class);
        }
    }
}
