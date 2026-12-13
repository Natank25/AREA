package io.github.natank25.backend.hooks;

import io.github.natank25.backend.common.LowercaseEnumConverter;
import jakarta.persistence.Converter;

public enum SubscriptionMode {
    POLL,
    WEBHOOK,
    SCHEDULE,
    MANUAL;

    /** Stores the value in lowercase, as the schema's CHECK constraint expects. */
    @Converter(autoApply = true)
    public static class DbConverter extends LowercaseEnumConverter<SubscriptionMode> {
        public DbConverter() {
            super(SubscriptionMode.class);
        }
    }
}
